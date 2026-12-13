package dev.edgevolume.universal;

import android.os.SystemClock;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

final class EdgeView extends View {
 interface Listener { void onDrag(float level); void onMute(); void onTouching(boolean touching); }
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path body=new Path(), icon=new Path(), clip=new Path();
 private final RectF track=new RectF(), fill=new RectF(), arc=new RectF();
 private final float density;
 private final Listener listener;
 private final boolean right;
 private boolean dragging,iconTap,narrowTap,expandedTarget,muted,drawn;
 private float reveal,widthMix,level,targetLevel,muteMix,downY;
 private float previousReveal,previousWidth,previousLevel,previousMute;
 private final Motion revealAnim=new Motion(),widthAnim=new Motion(),levelAnim=new Motion(),muteAnim=new Motion(),pulseAnim=new Motion();
 private float pulse,previousPulse;
 private boolean disposed;
 private int openingFrames;
 private static final class Motion {
  float from,to,value;long duration,start=-1;boolean running;PathInterpolator easing;Runnable done;
  void begin(float a,float b,long ms,PathInterpolator curve,Runnable end){from=a;to=b;value=a;duration=ms;start=-1;easing=curve;done=end;running=true;}
  float tick(long now){if(!running)return value;if(start<0)start=now;float t=Math.min(1f,(now-start)/(float)duration);value=from+(to-from)*easing.getInterpolation(t);if(t>=1)running=false;return value;}
  void stop(float current){running=false;value=current;done=null;}
 }
 private void advance(long now){
  reveal=revealAnim.tick(now);widthMix=widthAnim.tick(now);level=levelAnim.tick(now);muteMix=muteAnim.tick(now);pulse=pulseAnim.tick(now);
  if(!revealAnim.running&&revealAnim.done!=null){Runnable end=revealAnim.done;revealAnim.done=null;post(()->{if(!disposed&&!revealAnim.running&&reveal<=.003f)end.run();});}
  if(revealAnim.running||widthAnim.running||levelAnim.running||muteAnim.running||pulseAnim.running)postInvalidateOnAnimation();
 }
 EdgeView(Context c,boolean right,Listener listener){
  super(c);this.right=right;this.listener=listener;density=getResources().getDisplayMetrics().density;
  setContentDescription("Media volume slider");
 }
 private float dp(float v){return v*density;}
 private float clamp(float v){return Math.max(0,Math.min(1,v));}
 private float lerp(float a,float b,float f){return a+(b-a)*f;}
 private float span(){return Math.min(dp(190),Math.max(0,getHeight()-dp(64)));}
 private float top(){return (getHeight()-span())*.5f;}
 private float bodyWidth(float mix){return dp(28+29*mix);}
 private float trackInset(float mix){return dp(5);}
 private float fraction(MotionEvent e){return clamp((top()+span()-dp(5)-e.getY())/Math.max(1,span()-dp(10)));}
 void setLevel(float v,boolean m,boolean animate){
  targetLevel=clamp(v);muted=m;float to=m?0:targetLevel,mt=m?1:0;
  if(!animate){level=to;muteMix=mt;levelAnim.stop(to);muteAnim.stop(mt);invalidate();return;}
  levelAnim.begin(level,to,170,new PathInterpolator(.24f,.15f,.22f,1),null);
  muteAnim.begin(muteMix,mt,190,new PathInterpolator(.25f,0,.2f,1),null);postInvalidateOnAnimation();
 }
 void expand(boolean expanded){
  if(expandedTarget==expanded)return;expandedTarget=expanded;
  widthAnim.begin(widthMix,expanded?1:0,expanded?235:220,new PathInterpolator(.26f,.12f,.30f,1),null);postInvalidateOnAnimation();
 }
 void pulse(){
  if(expandedTarget||reveal<.6f)return;
  pulseAnim.begin(0,1,300,new PathInterpolator(.25f,0,.65f,1),null);postInvalidateOnAnimation();
 }
 private float bulge(float phase){return phase<=0||phase>=1?0:(float)Math.sin(Math.PI*phase);}
 void reveal(boolean show,Runnable finished){
  if(show&&reveal<.01f)openingFrames=0;
  revealAnim.begin(reveal,show?1:0,show?210:235,show?new PathInterpolator(.24f,.10f,.28f,1):new PathInterpolator(.52f,0,.72f,1),finished);
  postInvalidateOnAnimation();
 }
 private void shape(float w,float mix){
  float t=top(),b=t+span(),shoulder=dp(27+9*mix),bend=dp(10+13*mix);
  body.reset();body.moveTo(0,t-shoulder);
  body.cubicTo(0,t-shoulder*.30f,w*.04f,t-shoulder*.12f,w*.52f,t-dp(5));
  body.cubicTo(w*.85f,t+dp(1),w,t+dp(8),w,t+bend);
  body.lineTo(w,b-bend);
  body.cubicTo(w,b-dp(8),w*.85f,b-dp(1),w*.52f,b+dp(5));
  body.cubicTo(w*.04f,b+shoulder*.12f,0,b+shoulder*.30f,0,b+shoulder);
  body.close();
 }
 private void color(int color,float opacity){paint.setColor(color);paint.setAlpha(Math.round(Color.alpha(color)*clamp(opacity)));}
 private void capsule(Canvas c,float r,float mix,float vol,float mm,float pulsePhase,float opacity){
  if(r<.003f||opacity<=0)return;
  c.save();
  float w=bodyWidth(mix),t=top(),b=t+span(),inset=trackInset(mix);
  float outer=(w+dp(10)*bulge(pulsePhase)*(1-mix))*r;
  shape(outer,mix);color(Color.BLACK,opacity);c.drawPath(body,paint);
  c.clipPath(body);
  // Translate the capsule out of the edge instead of squeezing its glyph and corners.
  float shift=(1-r)*(w+dp(4));
  float trackRight=w-dp(10+mix);
  track.set(inset-shift,t+dp(5),trackRight-shift,b-dp(5));
  float rad=track.width()*.5f;
  color(0xff424242,opacity*clamp((r-.13f)/.45f));c.drawRoundRect(track,rad,rad,paint);
  float trackAlpha=clamp((r-.13f)/.45f);float amount=clamp(vol);
  if(amount>.001f){
   float h=Math.max(track.width(),track.height()*amount);h=Math.min(h,track.height());
   float rr=Math.min(rad,h*.5f);
   fill.set(track.left,track.bottom-h,track.right,track.bottom);
   color(0xfffafafa,opacity*trackAlpha);c.drawRoundRect(fill,rr,rr,paint);
  }
  float iconAlpha=clamp((mix-.35f)/.5f)*opacity*clamp((r-.20f)/.55f);
  if(iconAlpha>.002f){
   c.save();c.translate(track.centerX(),track.bottom-dp(18));if(right)c.scale(-1,1);
   c.scale(density,density);
   int normal=amount>.16f?0xff373737:0xffe3e3e3;
   drawSpeaker(c,normal,iconAlpha*(1-mm),false);
   drawSpeaker(c,0xffea174c,iconAlpha*mm,true);
   c.restore();
  }
  c.restore();
 }
 private void drawSpeaker(Canvas c,int color,float alpha,boolean silent){
  if(alpha<=.001f)return;
  color(color,alpha);paint.setStyle(Paint.Style.FILL);
  icon.reset();
  // Rounded speaker body, separately spaced waves, traced to the proportions in the reference.
  icon.moveTo(-8.4f,-4.1f);icon.lineTo(-5.6f,-4.1f);icon.lineTo(-1.1f,-7.7f);
  icon.cubicTo(.5f,-9,2.0f,-8.0f,2.0f,-6.1f);icon.lineTo(2.0f,6.1f);
  icon.cubicTo(2.0f,8.0f,.5f,9,-1.1f,7.7f);icon.lineTo(-5.6f,4.1f);icon.lineTo(-8.4f,4.1f);
  icon.quadTo(-10.1f,4.1f,-10.1f,2.3f);icon.lineTo(-10.1f,-2.3f);icon.quadTo(-10.1f,-4.1f,-8.4f,-4.1f);icon.close();c.drawPath(icon,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.45f);paint.setStrokeCap(Paint.Cap.ROUND);
  if(silent){c.drawLine(-6.9f,-8.4f,8.8f,7.6f,paint);}
  else{
   icon.reset();icon.moveTo(4.2f,-3.7f);icon.quadTo(7.6f,0,4.2f,3.7f);c.drawPath(icon,paint);
   icon.reset();icon.moveTo(6.6f,-6.2f);icon.quadTo(12.5f,0,6.6f,6.2f);c.drawPath(icon,paint);
  }
  paint.setStyle(Paint.Style.FILL);
 }
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);if(disposed||span()<=0)return;advance(SystemClock.uptimeMillis());
  if(!drawn){previousReveal=reveal;previousWidth=widthMix;previousLevel=level;previousMute=muteMix;previousPulse=pulse;drawn=true;}
  c.save();if(right){c.translate(getWidth(),0);c.scale(-1,1);}
  // Short temporal exposure: three velocity-dependent samples, not a permanent blur.
  float velocity=Math.abs(reveal-previousReveal)+Math.abs(widthMix-previousWidth)+Math.abs(level-previousLevel)+Math.abs(bulge(pulse)-bulge(previousPulse))*.2f;
  if(velocity>.012f){
   float intensity=clamp(velocity*5f);
   for(int i=3;i>=1;i--){
    float f=i/4f;
    capsule(c,lerp(reveal,previousReveal,f),lerp(widthMix,previousWidth,f),lerp(level,previousLevel,f),lerp(muteMix,previousMute,f),lerp(pulse,previousPulse,f),intensity*.15f);
   }
  }
  capsule(c,reveal,widthMix,level,muteMix,pulse,1);
  c.restore();
  previousReveal=reveal;previousWidth=widthMix;previousLevel=level;previousMute=muteMix;previousPulse=pulse;
  if(revealAnim.running&&reveal>.02f&&reveal<.98f&&revealAnim.to==1)openingFrames++;
  if(!revealAnim.running&&reveal>=.98f&&openingFrames>0){android.util.Log.i("ViOS","Opening motion frames: "+openingFrames);openingFrames=0;}
  if(reveal>.05f&&getContext() instanceof VolumeService)((VolumeService)getContext()).frameDrawn(this);
 }
 @Override public boolean onTouchEvent(MotionEvent e){
  float x=right?getWidth()-e.getX():e.getX(),y=e.getY();
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    if(reveal<.5f||x>bodyWidth(widthMix)*reveal||y<top()||y>top()+span())return false;
    dragging=true;downY=y;narrowTap=widthMix<.55f;iconTap=!narrowTap&&y>top()+span()-dp(35);listener.onTouching(true);expand(true);return true;
   case MotionEvent.ACTION_MOVE:
    if(!dragging)return false;if(Math.abs(y-downY)>dp(5)){iconTap=false;narrowTap=false;}if(!iconTap&&!narrowTap)listener.onDrag(fraction(e));return true;
   case MotionEvent.ACTION_UP:
    if(!dragging)return false;if(iconTap){listener.onMute();performClick();}else if(!narrowTap)listener.onDrag(fraction(e));dragging=false;listener.onTouching(false);return true;
   case MotionEvent.ACTION_CANCEL:
    dragging=false;listener.onTouching(false);return true;
   default:return false;
  }
 }
 @Override public boolean performClick(){super.performClick();return true;}
 void dispose(){disposed=true;revealAnim.stop(reveal);widthAnim.stop(widthMix);levelAnim.stop(level);muteAnim.stop(muteMix);pulseAnim.stop(pulse);}
}
