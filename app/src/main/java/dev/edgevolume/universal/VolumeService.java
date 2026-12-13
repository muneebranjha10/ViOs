package dev.edgevolume.universal;
import android.accessibilityservice.AccessibilityService;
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
 static VolumeService active;
 private WindowManager windows; private AudioManager audio; private SharedPreferences prefs;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final HashSet<Integer> consumed=new HashSet<>();
 private EdgeView view; private boolean touching,closing; private int restoreVolume=1,lastVolume=-1; private boolean lastMuted;
 private final Runnable hide=()->closeAnimated();
 private final Runnable poll=new Runnable(){public void run(){if(view!=null&&!closing){if(!available()){remove();return;}sync(false);if(view!=null)handler.postDelayed(this,200);}}};
 private final SharedPreferences.OnSharedPreferenceChangeListener settings=(p,k)->{if(!enabled()||"right".equals(k)||"position".equals(k))remove();};
 @Override protected void onServiceConnected(){super.onServiceConnected();windows=(WindowManager)getSystemService(WINDOW_SERVICE);audio=(AudioManager)getSystemService(AUDIO_SERVICE);prefs=getSharedPreferences("edge",MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(settings);active=this;}
 boolean enabled(){return prefs!=null&&prefs.getBoolean("enabled",true);}
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private boolean available(){if(!enabled()||audio==null||audio.isVolumeFixed())return false;PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);KeyguardManager kg=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);return pm!=null&&pm.isInteractive()&&kg!=null&&!kg.isKeyguardLocked()&&audio.getMode()==AudioManager.MODE_NORMAL;}
 @Override protected boolean onKeyEvent(KeyEvent e){int key=e.getKeyCode();if(key!=KeyEvent.KEYCODE_VOLUME_UP&&key!=KeyEvent.KEYCODE_VOLUME_DOWN&&key!=KeyEvent.KEYCODE_VOLUME_MUTE)return false;if(e.getAction()==KeyEvent.ACTION_UP)return consumed.remove(key);if(e.getAction()!=KeyEvent.ACTION_DOWN)return false;boolean prior=consumed.contains(key);if(!available())return prior;if(e.getRepeatCount()>0&&!prior)return false;try{if(!show(e.getRepeatCount()>0||prefs.getBoolean("wide",true)))return prior;if(key!=KeyEvent.KEYCODE_VOLUME_MUTE||e.getRepeatCount()==0)audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,key==KeyEvent.KEYCODE_VOLUME_UP?AudioManager.ADJUST_RAISE:key==KeyEvent.KEYCODE_VOLUME_DOWN?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_TOGGLE_MUTE,0);consumed.add(key);sync(true);scheduleHide();return true;}catch(RuntimeException ex){remove();return prior;}}
 boolean test(){if(!available())return false;boolean ok=show(true);if(ok)scheduleHide();return ok;}
 private boolean show(boolean expand){if(view!=null&&!closing){if(expand)view.expand(true);return true;}if(view!=null){closing=false;view.reveal(true,null);if(expand)view.expand(true);handler.removeCallbacks(poll);handler.postDelayed(poll,200);return true;}
 boolean right=prefs.getBoolean("right",false);EdgeView candidate=new EdgeView(this,right,this);
 int screen=getResources().getDisplayMetrics().heightPixels,h=Math.min(dp(280),screen);
 WindowManager.LayoutParams params=new WindowManager.LayoutParams(dp(60),h,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
 params.gravity=Gravity.TOP|(right?Gravity.RIGHT:Gravity.LEFT);params.y=Math.max(0,Math.min(screen-h,Math.round(screen*prefs.getInt("position",42)/100f-h/2f)));params.setTitle("ViOS");
 try{windows.addView(candidate,params);}catch(RuntimeException ex){return false;}view=candidate;closing=false;lastVolume=-1;sync(false);if(view==null)return false;view.reveal(true,null);view.expand(expand);handler.removeCallbacks(poll);handler.postDelayed(poll,200);return true;}
 private void sync(boolean animated){if(view==null)return;try{int n=audio.getStreamVolume(AudioManager.STREAM_MUSIC),max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);boolean muted=audio.isStreamMute(AudioManager.STREAM_MUSIC)||n==0;if(n!=lastVolume||muted!=lastMuted){lastVolume=n;lastMuted=muted;if(n>0&&!muted)restoreVolume=n;view.setLevel(max==0?0:n/(float)max,muted,animated);}}catch(RuntimeException ex){remove();}}
 private void scheduleHide(){handler.removeCallbacks(hide);if(!touching)handler.postDelayed(hide,prefs.getInt("timeout",2200));}
 private void closeAnimated(){if(view==null||closing||touching)return;closing=true;handler.removeCallbacks(poll);EdgeView old=view;old.reveal(false,()->{if(view==old&&closing)remove();});}
 private void remove(){handler.removeCallbacks(hide);handler.removeCallbacks(poll);EdgeView old=view;view=null;closing=false;touching=false;if(old!=null){old.dispose();try{windows.removeViewImmediate(old);}catch(RuntimeException ignored){}}}
 @Override public void onDrag(float level){try{int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),n=Math.round(level*max);if(n>0&&audio.isStreamMute(AudioManager.STREAM_MUSIC))audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0);if(n!=audio.getStreamVolume(AudioManager.STREAM_MUSIC))audio.setStreamVolume(AudioManager.STREAM_MUSIC,n,0);sync(false);}catch(RuntimeException ex){remove();}}
 @Override public void onMute(){try{if(audio.isStreamMute(AudioManager.STREAM_MUSIC)||audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0){audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_UNMUTE,0);if(audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0)audio.setStreamVolume(AudioManager.STREAM_MUSIC,Math.min(restoreVolume,audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)),0);}else audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_MUTE,0);sync(true);}catch(RuntimeException ex){remove();}}
 @Override public void onTouching(boolean t){touching=t;scheduleHide();}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(view!=null&&!available())remove();}
 @Override public void onInterrupt(){remove();}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);remove();}
 @Override public boolean onUnbind(Intent i){cleanup();return super.onUnbind(i);}
 @Override public void onDestroy(){cleanup();super.onDestroy();}
 private void cleanup(){remove();consumed.clear();handler.removeCallbacksAndMessages(null);if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(settings);if(active==this)active=null;}
}
