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
 static volatile int keyCount=0, fallbackCount=0, frames=0;
 static volatile boolean verified=false;
 private int stream=AudioManager.STREAM_MUSIC;
 private final int[] streams={AudioManager.STREAM_MUSIC,AudioManager.STREAM_RING,AudioManager.STREAM_NOTIFICATION,AudioManager.STREAM_ALARM,AudioManager.STREAM_SYSTEM,AudioManager.STREAM_VOICE_CALL};
 private final int[] observed=new int[streams.length];
 private final boolean[] mutes=new boolean[streams.length];
 private boolean sampled;
 private int preferredStream(){int mode=audio.getMode();return mode==AudioManager.MODE_IN_CALL||mode==AudioManager.MODE_IN_COMMUNICATION?AudioManager.STREAM_VOICE_CALL:AudioManager.STREAM_MUSIC;}
 private int minVolume(){return Build.VERSION.SDK_INT>=28?audio.getStreamMinVolume(stream):0;}
 void frameDrawn(EdgeView v){if(v==view){frames++;currentFrameDrawn=true;handler.removeCallbacks(visibleWatchdog);if(!verified){verified=true;report("Overlay frame drawn");}}}
 private boolean receiverRegistered;
 private long lastOwnChange;
 private final Runnable monitor=new Runnable(){public void run(){if(active!=VolumeService.this)return;observeVolume();handler.postDelayed(this,250);}};
 private final BroadcastReceiver volumeReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){observeVolume();}};
 private void report(String msg){diagnostic=msg;Log.i("ViOS",msg);}
 private void fail(String msg,RuntimeException ex){diagnostic=msg+": "+ex.getClass().getSimpleName()+" "+ex.getMessage();Log.e("ViOS",msg,ex);}
 private void baseline(){if(audio==null)return;for(int i=0;i<streams.length;i++){try{observed[i]=audio.getStreamVolume(streams[i]);mutes[i]=audio.isStreamMute(streams[i]);}catch(RuntimeException ex){observed[i]=-1;}}sampled=true;}
 private void observeVolume(){if(audio==null||prefs==null)return;try{int changed=-1,preferred=preferredStream();for(int i=0;i<streams.length;i++){try{int n=audio.getStreamVolume(streams[i]);boolean m=audio.isStreamMute(streams[i]);if(sampled&&observed[i]>=0&&(observed[i]!=n||mutes[i]!=m)&&(changed<0||streams[i]==preferred))changed=streams[i];observed[i]=n;mutes[i]=m;}catch(RuntimeException ignored){}}sampled=true;if(changed<0||!prefs.getBoolean("fallback",true)||!available()||touching||SystemClock.uptimeMillis()-lastOwnChange<200)return;fallbackCount++;if(stream!=changed){stream=changed;lastVolume=-1;}report("Native volume change detected: stream "+stream);if(showForVolume(false)){sync(true);scheduleHide();}}catch(RuntimeException ex){fail("Volume observer",ex);}}

 private WindowManager windows; private AudioManager audio; private SharedPreferences prefs;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final HashSet<Integer> consumed=new HashSet<>();
 private EdgeView view; private int volumeSteps; private boolean currentFrameDrawn;
 private boolean touching,closing; private int restoreVolume=1,lastVolume=-1; private boolean lastMuted;
 private final Runnable visibleWatchdog=()->{if(view!=null&&!closing&&!currentFrameDrawn){report("Opening watchdog: restoring visible panel");EdgeView recovering=view;recovering.recoverVisible();handler.postDelayed(()->{if(view==recovering&&!closing&&!currentFrameDrawn){verified=false;report("Overlay did not draw; native control retained");remove();}},650);}};
 private final Runnable hide=()->closeAnimated();
 private final Runnable poll=new Runnable(){public void run(){if(view!=null&&!closing){if(!available()){remove();return;}sync(false);if(view!=null)handler.postDelayed(this,200);}}};
 private final SharedPreferences.OnSharedPreferenceChangeListener settings=(p,k)->{if(!enabled()||"right".equals(k)||"position".equals(k))remove();if("replace".equals(k)||"enabled".equals(k))configureKeys();};
 private void configureKeys(){try{AccessibilityServiceInfo info=getServiceInfo();if(info!=null){if(enabled()&&prefs.getBoolean("replace",false))info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;else info.flags&=~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;setServiceInfo(info);}}catch(RuntimeException ex){fail("Request key filtering",ex);}}
 @Override protected void onServiceConnected(){super.onServiceConnected();windows=(WindowManager)getSystemService(WINDOW_SERVICE);audio=(AudioManager)getSystemService(AUDIO_SERVICE);prefs=getSharedPreferences("edge",MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(settings);active=this;keyCount=0;fallbackCount=0;frames=0;verified=false;configureKeys();report("Connected; observing native volume");baseline();if(!receiverRegistered){try{IntentFilter filter=new IntentFilter("android.media.VOLUME_CHANGED_ACTION");filter.addAction("android.media.STREAM_MUTE_CHANGED_ACTION");if(Build.VERSION.SDK_INT>=33)registerReceiver(volumeReceiver,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(volumeReceiver,filter);receiverRegistered=true;}catch(RuntimeException ex){fail("Broadcast unavailable; polling active",ex);}}handler.removeCallbacks(monitor);handler.post(monitor);}
 boolean enabled(){return prefs!=null&&prefs.getBoolean("enabled",true);}
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private String blocked(){if(!enabled())return "Master switch disabled";if(audio==null||windows==null)return "System services unavailable";if(audio.isVolumeFixed())return "Device uses fixed volume";PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);KeyguardManager kg=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);if(pm==null||!pm.isInteractive())return "Screen off";if(kg!=null&&kg.isKeyguardLocked())return "Device locked";return null;}
 private boolean available(){return blocked()==null;}
 @Override protected boolean onKeyEvent(KeyEvent e){int key=e.getKeyCode();if(key!=KeyEvent.KEYCODE_VOLUME_UP&&key!=KeyEvent.KEYCODE_VOLUME_DOWN&&key!=KeyEvent.KEYCODE_VOLUME_MUTE)return false;if(e.getAction()==KeyEvent.ACTION_UP)return consumed.remove(key);if(e.getAction()!=KeyEvent.ACTION_DOWN)return false;keyCount++;boolean prior=consumed.contains(key);String reason=blocked();if(reason!=null){report("Key received; "+reason);return prior;}report("Hardware volume key received");if(!prefs.getBoolean("replace",false)||!verified)return prior;if(e.getRepeatCount()>0&&!prior)return false;if(!prior&&view==null){stream=preferredStream();lastVolume=-1;}try{if(!showForVolume(e.getRepeatCount()>0))return prior;lastOwnChange=SystemClock.uptimeMillis();if(key!=KeyEvent.KEYCODE_VOLUME_MUTE||e.getRepeatCount()==0)audio.adjustStreamVolume(stream,key==KeyEvent.KEYCODE_VOLUME_UP?AudioManager.ADJUST_RAISE:key==KeyEvent.KEYCODE_VOLUME_DOWN?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_TOGGLE_MUTE,0);consumed.add(key);baseline();sync(true);scheduleHide();return true;}catch(RuntimeException ex){fail("Hardware volume control",ex);remove();return prior;}}
 boolean test(){String reason=blocked();if(reason!=null){report("Test blocked: "+reason);return false;}remove();stream=preferredStream();lastVolume=-1;boolean ok=show(prefs.getBoolean("wide",false));if(ok){sync(false);report("Test overlay attached; waiting for visible frame");scheduleHide();}return ok;}
 private boolean showForVolume(boolean held){boolean already=view!=null&&!closing;if(!already)volumeSteps=0;volumeSteps++;boolean expand=prefs.getBoolean("wide",false)||held||volumeSteps>=3;boolean ok=show(expand);if(ok&&already&&!expand)view.pulse();return ok;}
 private boolean show(boolean expand){if(view!=null&&!closing){if(expand)view.expand(true);return true;}if(view!=null){closing=false;view.reveal(true,null);if(expand)view.expand(true);handler.removeCallbacks(poll);handler.postDelayed(poll,200);return true;}
 boolean right=prefs.getBoolean("right",false);EdgeView candidate=new EdgeView(this,right,this);
 android.graphics.Point size=new android.graphics.Point();windows.getDefaultDisplay().getRealSize(size);int screen=size.y,h=Math.min(dp(320),screen);
 WindowManager.LayoutParams params=new WindowManager.LayoutParams(dp(72),h,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);
 params.gravity=Gravity.TOP|(right?Gravity.RIGHT:Gravity.LEFT);params.y=Math.max(0,Math.min(screen-h,Math.round(screen*prefs.getInt("position",42)/100f-h/2f)));params.setTitle("ViOS");params.windowAnimations=0;if(Build.VERSION.SDK_INT>=30){params.setFitInsetsTypes(0);params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;}
 try{windows.addView(candidate,params);}catch(RuntimeException ex){fail("Overlay attach failed",ex);return false;}view=candidate;currentFrameDrawn=false;closing=false;lastVolume=-1;sync(false);if(view==null)return false;view.reveal(true,null);view.expand(expand);handler.removeCallbacks(visibleWatchdog);handler.postDelayed(visibleWatchdog,650);handler.removeCallbacks(poll);handler.postDelayed(poll,200);return true;}
 private void sync(boolean animated){if(view==null)return;try{int n=audio.getStreamVolume(stream),max=audio.getStreamMaxVolume(stream);boolean muted=audio.isStreamMute(stream)||n==0;if(n!=lastVolume||muted!=lastMuted){lastVolume=n;lastMuted=muted;if(n>0&&!muted)restoreVolume=n;view.setLevel((n-minVolume())/(float)Math.max(1,max-minVolume()),muted,animated);}}catch(RuntimeException ex){fail("Audio synchronization",ex);remove();}}
 private void scheduleHide(){handler.removeCallbacks(hide);if(!touching)handler.postDelayed(hide,prefs.getInt("timeout",2200));}
 private void closeAnimated(){if(view==null||closing||touching)return;closing=true;handler.removeCallbacks(poll);EdgeView old=view;old.reveal(false,()->{if(view==old&&closing)remove();});}
 private void remove(){handler.removeCallbacks(visibleWatchdog);handler.removeCallbacks(hide);handler.removeCallbacks(poll);EdgeView old=view;view=null;closing=false;touching=false;volumeSteps=0;if(old!=null){old.dispose();try{windows.removeViewImmediate(old);}catch(RuntimeException ignored){}}}
 @Override public void onDrag(float level){try{lastOwnChange=SystemClock.uptimeMillis();int max=audio.getStreamMaxVolume(stream),n=minVolume()+Math.round(level*(max-minVolume()));if(n>0&&audio.isStreamMute(stream))audio.adjustStreamVolume(stream,AudioManager.ADJUST_UNMUTE,0);if(n!=audio.getStreamVolume(stream))audio.setStreamVolume(stream,n,0);baseline();sync(false);}catch(RuntimeException ex){remove();}}
 @Override public void onMute(){try{lastOwnChange=SystemClock.uptimeMillis();if(audio.isStreamMute(stream)||audio.getStreamVolume(stream)==0){audio.adjustStreamVolume(stream,AudioManager.ADJUST_UNMUTE,0);if(audio.getStreamVolume(stream)==0)audio.setStreamVolume(stream,Math.min(restoreVolume,audio.getStreamMaxVolume(stream)),0);}else audio.adjustStreamVolume(stream,AudioManager.ADJUST_MUTE,0);baseline();sync(true);}catch(RuntimeException ex){remove();}}
 @Override public void onTouching(boolean t){touching=t;scheduleHide();}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(view!=null&&!available())remove();}
 @Override public void onInterrupt(){remove();}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);remove();}
 @Override public boolean onUnbind(Intent i){cleanup();return super.onUnbind(i);}
 @Override public void onDestroy(){cleanup();super.onDestroy();}
 private void cleanup(){if(receiverRegistered){try{unregisterReceiver(volumeReceiver);}catch(RuntimeException ignored){}receiverRegistered=false;}report("Accessibility service disconnected");verified=false;remove();consumed.clear();handler.removeCallbacksAndMessages(null);if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(settings);if(active==this)active=null;}
}
