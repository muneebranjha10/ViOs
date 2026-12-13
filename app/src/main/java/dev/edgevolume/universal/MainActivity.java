package dev.edgevolume.universal;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.AccessibilityManager;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.content.*;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;
public class MainActivity extends Activity {
 private LinearLayout root; private TextView status; private SharedPreferences prefs;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){refreshStatus();handler.postDelayed(this,500);}};
 private boolean systemEnabled(){try{AccessibilityManager m=(AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);if(m!=null)for(AccessibilityServiceInfo i:m.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){ServiceInfo si=i.getResolveInfo().serviceInfo;if(si!=null&&getPackageName().equals(si.packageName)&&VolumeService.class.getName().equals(si.name))return true;}String raw=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);if(raw!=null)for(String id:raw.split(":")){ComponentName c=ComponentName.unflattenFromString(id);if(new ComponentName(this,VolumeService.class).equals(c))return true;}}catch(RuntimeException ignored){}return false;}
 private void refreshStatus(){if(status==null)return;boolean enabled=systemEnabled(),connected=VolumeService.active!=null;status.setText((connected?"● Service connected":enabled?"◉ Enabled in Android; service not connected":"○ Accessibility disabled")+"\nHardware volume keys: "+VolumeService.keyCount+"\nOverlay frames: "+VolumeService.frames+"\nFallback changes: "+VolumeService.fallbackCount+"\nLast result: "+VolumeService.diagnostic);status.setTextColor(connected?0xff9fe3bb:0xffffbf69);}
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("edge",MODE_PRIVATE);setVolumeControlStream(AudioManager.STREAM_MUSIC);
 ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(24),dp(24),dp(24),dp(24));root.setBackgroundColor(Color.BLACK);scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);
 getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
 text("ViOS",40,Color.WHITE,true);text("0.1.5 · Rootless spring port",13,0xffaaaaaa,false);text("Universal edge volume",17,0xffaaaaaa,false);
 status=text("Accessibility",14,0xffaaaaaa,false);
 button("Enable accessibility",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
 button("Test volume panel",()->{VolumeService s=VolumeService.active;if(s==null||!s.test())Toast.makeText(this,s==null?"Service not connected. Toggle ViOS off and on in Accessibility settings.":VolumeService.diagnostic,Toast.LENGTH_LONG).show();refreshStatus();});
 button("Test renderer (no accessibility)",()->{android.app.Dialog d=new android.app.Dialog(this);EdgeView preview=new EdgeView(this,false,new EdgeView.Listener(){public void onDrag(float n){}public void onMute(){}public void onTouching(boolean t){}});d.setContentView(preview);android.view.Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);}d.show();if(w!=null)w.setLayout(dp(80),dp(320));preview.setLevel(.65f,false,false);preview.reveal(true,null);preview.postDelayed(()->{if(d.isShowing())preview.pulse();},800);preview.postDelayed(()->{if(d.isShowing())preview.expand(true);},1600);d.setOnDismissListener(x->preview.dispose());});
 button("Copy diagnostics",()->{refreshStatus();android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("ViOS diagnostics",status.getText()+"\nAndroid "+android.os.Build.VERSION.RELEASE+" / "+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL));Toast.makeText(this,"Diagnostics copied",Toast.LENGTH_SHORT).show();});
 text("Controls",21,Color.WHITE,true);toggle("Enable custom volume panel","enabled",true);toggle("Native volume detection","fallback",true);toggle("Replace hardware keys (experimental)","replace",false);toggle("Right edge (off = left)","right",false);toggle("Wide slider on first press","wide",false);
 slider("Vertical position","position",42,15,85,"%");slider("Auto close delay","timeout",2200,1000,5000," ms");
 text("Native volume detection is enabled by default; the stock panel may also appear. Test the overlay before enabling key replacement. Turn off other custom volume Accessibility services during testing.",14,0xffaaaaaa,false);
 if(android.os.Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());v.setPadding(dp(24)+x.left,dp(24)+x.top,dp(24)+x.right,dp(24)+x.bottom);return i;});root.requestApplyInsets();}
 }
 private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(8),0,dp(8));root.addView(t);return t;}
 private void button(String s,Runnable a){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);GradientDrawable bg=new GradientDrawable();bg.setColor(0xff1c1c1e);bg.setCornerRadius(dp(16));b.setBackground(bg);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.topMargin=dp(8);root.addView(b,p);b.setOnClickListener(v->a.run());}
 private void toggle(String s,String k,boolean d){Switch w=new Switch(this);w.setText(s);w.setTextColor(Color.WHITE);w.setPadding(0,dp(12),0,dp(12));w.setChecked(prefs.getBoolean(k,d));w.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean(k,b).apply());root.addView(w);}
 private void slider(String s,String k,int d,int min,int max,String unit){int n=prefs.getInt(k,d);TextView l=text(s+" · "+n+unit,14,0xffcccccc,false);SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(n-min);root.addView(bar);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int x,boolean u){l.setText(s+" · "+(x+min)+unit);if(u)prefs.edit().putInt(k,x+min).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}
 @Override protected void onResume(){super.onResume();handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
