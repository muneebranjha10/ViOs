package dev.edgevolume.universal;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.util.Log;
import android.app.KeyguardManager;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import java.util.HashSet;
public final class VolumeService extends AccessibilityService implements EdgeView.Listener {
 static volatile VolumeService active;
 static volatile String diagnostic="Service not bound";
 static volatile int keyCount=0, fallbackCount=0;
 private int observedVolume=-1; private boolean observedMuted; private boolean receiverRegistered;
 private long lastOwnChange;
 private final Runnable monitor=new Runnable(){public void run(){if(active!=VolumeService.this)return;observeVolume();handler.postDelayed(this,350);}};
 private final BroadcastReceiver volumeReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){observeVolume();}};
 private void report(String msg){diagnostic=msg;Log.i("ViOS",msg);}
 private void fail(String msg,RuntimeException ex){diagnostic=msg+": "+ex.getClass().getSimpleName()+" "+ex.getMessage();Log.e("ViOS",msg,ex);}
 private void baseline(){if(audio==null)return;try{observedVolume=audio.getStreamVolume(AudioManager.STREAM_MUSIC);observedMuted=audio.isStreamMute(AudioManager.STREAM_MUSIC);}catch(RuntimeException ex){fail("Read media volume",ex);}}
 private void observeVolume(){if(audio==null)return;try{int n=audio.getStreamVolume(AudioManager.STREAM_MUSIC);boolean m=audio.isStreamMute(AudioManager.STREAM_MUSIC);boolean changed=observedVolume>=0&&(n!=observedVolume||m!=observedMuted);observedVolume=n;observedMuted=m;if(!changed||!prefs.getBoolean("fallback",true)||!available()||touching||SystemClock.uptimeMillis()-lastOwnChange<350)return;fallbackCount++;report("Media volume change detected (fallback)");if(show(prefs.getBoolean("wide",false))){sync(true);scheduleHide();}}catch(RuntimeException ex){fail("Volume observer",ex);}}

 private WindowManager windows; private AudioManager audio; private SharedPreferences prefs;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final HashSet<Integer> consumed=new HashSet<>();
 private EdgeView view; private boolean touching,closing; private int restoreVolume=1,lastVolume=-1; private boolean lastMuted;
 private final Runnable hide=()->closeAnimated();
 private final Runnable poll=new Runnable(){public void run(){if(view!=null&&!closing){if(!available()){remove();return;}sync(false);if(view!=null)handler.postDelayed(this,200);}}};
 private final SharedPreferences.OnSharedPreferenceChangeListener settings=(p,k)->{if(!enabled()||"right".equals(k)||"position".equals(k))remove();};
 @Override protected void onServiceConnected(){super.onServiceConnected();windows=(WindowManager)getSystemService(WINDOW_SERVICE);audio=(AudioManager)getSystemService(AUDIO_SERVICE);prefs=getSharedPreferences("edge",MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(settings);active=this;keyCount=0;fallbackCount=0;try{AccessibilityServiceInfo info=getServiceInfo();if(info!=null){info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;setServiceInfo(info);}report("Connected; key filter requested");}catch(RuntimeException ex){fail("Request key filtering",ex);}baseline();if(!receiverRegistered){try{IntentFilter filter=new IntentFilter("android.media.VOLUME_CHANGED_ACTION");if(Build.VERSION.SDK_INT>=33)registerReceiver(volumeReceiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(volumeReceiver,filter);receiverRegistered=true;}catch(RuntimeException ex){fail("Broadcast unavailable; polling active",ex);}}handler.removeCallbacks(monitor);handler.post(monitor);}
 boolean enabled(){return prefs!=null&&prefs.getBoolean("enabled",true);}
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private String blocked(){if(!enabled())return "Master switch disabled";if(audio==null||windows==null)return "System services unavailable";if(audio.isVolumeFixed())return "Device uses fixed volume";PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);KeyguardManager kg=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);if(pm==null||!pm.isInteractive())return "Screen off";if(kg!=null&&kg.isKeyguardLocked())return "Device locked";int mode=audio.getMode();if(mode!=AudioManager.MODE_NORMAL)return "Audio mode "+mode+" (call or communication)";return null;}
 private boolean available(){return blocked()==null;}
 @Override protected boolean onKeyEvent(KeyEvent e){int key=e.getKeyCode();if(key!=KeyEvent.KEYCODE_VOLUME_UP&&key!=KeyEvent.KEYCODE_VOLUME_DOWN&&key!=KeyEvent.KEYCODE_VOLUME_MUTE)return false;if(e.getAction()==KeyEvent.ACTION_UP)return consumed.remove(key);if(e.getAction()!=KeyEvent.ACTION_DOWN)return false;keyCount++;boolean prior=consumed.contains(key);String reason=blocked();if(reason!=null){report("Key received; "+reason);return prior;}report("Hardware volume key received");if(e.getRepeatCount()>0&&!prior)return false;try{if(!show(e.getRepeatCount()>0||prefs.getBoolean("wide",false)))return prior;lastOwnChange=SystemClock.uptimeMillis();if(key!=KeyEvent.KEYCODE_VOLUME_MUTE||e.getRepeatCount()==0)audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,key==KeyEvent.KEYCODE_VOLUME_UP?AudioManager.ADJUST_RAISE:key==KeyEvent.KEYCODE_VOLUME_DOWN?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_TOGGLE_MUTE,0);consumed.add(key);baseline();sync(true);scheduleHide();return true;}catch(RuntimeException ex){fail("Hardware volume control",ex);remove();return prior;}}
 boolean test(){String reason=blocked();if(reason!=null){report("Test blocked: "+reason);return false;}boolean ok=show(prefs.getBoolean("wide",false));if(ok){report("Test overlay opened; tap narrow capsule to expand");scheduleHide();}return ok;}
 private boolean show(boolean expand){if(view!=null&&!closing){if(expand)view.expand(true);return true;}if(view!=null){closing=false;view.reveal(true,null);if(expand)view.expand(true);handler.removeCallbacks(poll);handler.postDelayed(poll,200);return true;}
 boolean right=prefs.getBoolean("right",false);EdgeView candidate=new EdgeView(this,right,this);
 int screen=getResources().getDisplayMetrics().heightPixels,h=Math.min(dp(280),screen);
 WindowManager.LayoutParams params=new WindowManager.LayoutParams(dp(60),h,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
 params.gravity=Gravity.TOP|(right?Gravity.RIGHT:Gravity.LEFT);params.y=Math.max(0,Math.min(screen-h,Math.round(screen*prefs.getInt("position",42)/100f-h/2f)));params.setTitle("ViOS");
 try{windows.addView(candidate,params);}catch(RuntimeException ex){fail("Overlay attach failed",ex);return false;}view=candidate;closing=false;lastVolume=-1;sync(false);if(view==null)return false;view.reveal(true,null);view.expand(expand);handler.removeCallbacks(poll);handler.postDelayed(poll,200);return true;}
 private void sync(boolean animated){if(view==null)return;try{int n=audio.getStreamVolume(AudioManager.STREAM_MUSIC),max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);boolean muted=audio.isStreamMute(AudioManager.STREAM_MUSIC)||n==0;if(n!=lastVolume||muted!=lastMuted){lastVolume=n;lastMuted=muted;if(n>0&&!muted)restoreVolume=n;view.setLevel(max==0?0:n/(float)max,muted,animated);}}catch(RuntimeException ex){remove();}}
 private void scheduleHide(){handler.removeCallbacks(hide);if(!touching)handler.postDelayed(hide,prefs.getInt("timeout",2200));}
 private void closeAnimated(){if(view==null||closing||touching)return;closing=true;handler.removeCallbacks(poll);EdgeView old=view;old.reveal(false,()->{if(view==old&&closing)remove();});}
 private void remove(){handler.removeCallbacks(hide);handler.removeCallbacks(poll);EdgeView old=view;view=null;closing=false;touching=false;if(old!=null){old.dispose();try{windows.removeViewImmediate(old);}catch(RuntimeException ignored){}}}
 @Override public void onDrag(float level){try{lastOwnChange=SystemClock.uptimeMillis();int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),n=Math.round(level*max);if(n>0&&audio.isStreamMute(AudioManager.STREAM_MUSIC))audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0);if(n!=audio.getStreamVolume(AudioManager.STREAM_MUSIC))audio.setStreamVolume(AudioManager.STREAM_MUSIC,n,0);baseline();sync(false);}catch(RuntimeException ex){remove();}}
 @Override public void onMute(){try{lastOwnChange=SystemClock.uptimeMillis();if(audio.isStreamMute(AudioManager.STREAM_MUSIC)||audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0){audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0);if(audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0)audio.setStreamVolume(AudioManager.STREAM_MUSIC,Math.min(restoreVolume,audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)),0);}else audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_MUTE,0);baseline();sync(true);}catch(RuntimeException ex){remove();}}
 @Override public void onTouching(boolean t){touching=t;scheduleHide();}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(view!=null&&!available())remove();}
 @Override public void onInterrupt(){remove();}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);remove();}
 @Override public boolean onUnbind(Intent i){cleanup();return super.onUnbind(i);}
 @Override public void onDestroy(){cleanup();super.onDestroy();}
 private void cleanup(){if(receiverRegistered){try{unregisterReceiver(volumeReceiver);}catch(RuntimeException ignored){}receiverRegistered=false;}report("Accessibility service disconnected");remove();consumed.clear();handler.removeCallbacksAndMessages(null);if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(settings);if(active==this)active=null;}
}
