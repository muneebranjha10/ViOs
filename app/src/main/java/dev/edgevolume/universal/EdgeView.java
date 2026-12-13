// SPDX-License-Identifier: GPL-3.0-only
// Portions adapted from Rootless by s23_hype, CapsuleView.kt and SpeakerGlyph.kt.
package dev.edgevolume.universal;

import android.os.SystemClock;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;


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
 // Port of Rootless CapsuleView.kt spring integrator (s23_hype, GPL-3.0).
 private final Spring revealAnim=new Spring(),widthAnim=new Spring(),levelAnim=new Spring(),muteAnim=new Spring(),stretchAnim=new Spring(),edgeAnim=new Spring();
 private float pulse,previousPulse,stretch;
 private long lastFrame,stretchUntil,edgeUntil;
 private boolean disposed,opening;
 private int openingFrames;
 private Runnable closeDone;
 private static final class Spring {
  float value,velocity,target;
  void reset(float x){value=target=x;velocity=0;}
  void aim(float x){target=x;}
  void step(float k,float d,float dt){velocity+=((target-value)*k-velocity*d)*dt;value+=velocity*dt;if(Math.abs(target-value)<.002f&&Math.abs(velocity)<.01f){value=target;velocity=0;}}
  boolean moving(){return Math.abs(target-value)>=.002f||Math.abs(velocity)>=.01f;}
 }
 void recoverVisible(){if(disposed)return;revealAnim.reset(1);reveal=1;opening=false;closeDone=null;lastFrame=0;invalidate();}
 private void advance(long now){
  long nanos=System.nanoTime();
  float elapsed=lastFrame==0?1f/120f:Math.max(.001f,Math.min(.10f,(nanos-lastFrame)/1e9f));
  lastFrame=nanos;
  if(now>=stretchUntil)stretchAnim.aim(0);
  if(now>=edgeUntil)edgeAnim.aim(0);
  int steps=Math.max(1,Math.min(12,(int)Math.ceil(elapsed*120f)));
  float dt=elapsed/steps;
  for(int i=0;i<steps;i++){
   // Rootless exact-iOS portrait coefficients, default motion factors = 1.
   levelAnim.step(levelAnim.target<=.001f?240f:460f,levelAnim.target<=.001f?30f:40f,dt);
   if(levelAnim.value<0||levelAnim.value>1){levelAnim.value=clamp(levelAnim.value);levelAnim.velocity=0;}
   widthAnim.step(expandedTarget?440f:560f,expandedTarget?37f:42f,dt);
   revealAnim.step(revealAnim.target==0?520f:430f,revealAnim.target==0?43f:36f,dt);
   stretchAnim.step(330f,26f,dt);
   edgeAnim.step(820f,39f,dt);
   muteAnim.step(240f,30f,dt);
  }
  reveal=clamp(revealAnim.value);widthMix=clamp(widthAnim.value);level=clamp(levelAnim.value);muteMix=clamp(muteAnim.value);
  stretch=Math.max(-1.12f,Math.min(1.12f,stretchAnim.value));pulse=clamp(edgeAnim.value);
  if(revealAnim.target==0&&reveal<=.003f&&Math.abs(revealAnim.velocity)<.02f&&closeDone!=null){
   Runnable end=closeDone;closeDone=null;post(()->{if(!disposed&&revealAnim.target==0)end.run();});
  }
  if(revealAnim.moving()||widthAnim.moving()||levelAnim.moving()||muteAnim.moving()||stretchAnim.moving()||edgeAnim.moving()||now<stretchUntil||now<edgeUntil)postInvalidateOnAnimation();else lastFrame=0;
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
  if(!animate){level=to;muteMix=mt;levelAnim.reset(to);muteAnim.reset(mt);invalidate();return;}
  float delta=to-levelAnim.target;
  levelAnim.aim(to);muteAnim.aim(mt);
  if(Math.abs(delta)>.001f&&revealAnim.target>0){
   float amount=((to>=.999f&&delta>0)||(to<=.001f&&delta<0))?.96f:Math.min(.80f,.43f+Math.abs(delta)*1.5f);
   stretchAnim.aim(delta>0?amount:-amount);stretchUntil=SystemClock.uptimeMillis()+145L;
  }
  postInvalidateOnAnimation();
 }
 void expand(boolean expanded){
  if(expandedTarget==expanded)return;expandedTarget=expanded;widthAnim.aim(expanded?1:0);postInvalidateOnAnimation();
 }
 void pulse(){
  if(revealAnim.target==0)return;
  edgeAnim.aim(1);edgeUntil=SystemClock.uptimeMillis()+95L;postInvalidateOnAnimation();
 }
 private float bulge(float phase){return clamp(phase);}
 void reveal(boolean show,Runnable finished){
  closeDone=show?null:finished;
  if(show&&reveal<.01f){openingFrames=0;opening=true;revealAnim.reset(.04f);stretchAnim.reset(0);edgeAnim.reset(0);pulse();}
  revealAnim.aim(show?1:0);
  if(show){edgeAnim.aim(1);edgeUntil=SystemClock.uptimeMillis()+95L;}
  else{stretchAnim.aim(0);edgeAnim.aim(0);stretchUntil=edgeUntil=0;opening=false;}
  postInvalidateOnAnimation();
 }
 private void shape(float w,float mix,float t,float b){
  // Continuous tangent at the screen edge and the straight outer wall.
  float shoulder=dp(42+6*mix),bend=dp(17+10*mix);
  body.reset();body.moveTo(0,t-shoulder);
  body.cubicTo(0,t-dp(8),w,t-dp(16),w,t+bend);
  body.lineTo(w,b-bend);
  body.cubicTo(w,b+dp(16),0,b+dp(8),0,b+shoulder);
  body.close();
 }
 private void color(int color,float opacity){paint.setColor(color);paint.setAlpha(Math.round(Color.alpha(color)*clamp(opacity)));}
 private void capsule(Canvas c,float r,float mix,float vol,float mm,float pulsePhase,float opacity){
  if(r<.003f||opacity<=0)return;
  c.save();
  float w=bodyWidth(mix),inset=trackInset(mix);
  float elastic=stretch*(1-.45f*mix);
  float t=top()-Math.max(elastic,0)*dp(17),b=top()+span()+Math.max(-elastic,0)*dp(17);
  float cy=(t+b)*.5f,half=(b-t)*.5f*lerp(.64f,1,r);t=cy-half;b=cy+half;
  float outer=(w+dp(6.5f)*bulge(pulsePhase))*r;
  shape(outer,mix,t,b);color(Color.BLACK,opacity);c.drawPath(body,paint);
  c.clipPath(body);
  // Translate the capsule out of the edge instead of squeezing its glyph and corners.
  float shift=(1-r)*(w+dp(4));
  float trackRight=w-dp(8+mix);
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
   drawSpeaker(c,normal,iconAlpha*(1-mm),Math.max(.016f,amount));
   drawSpeaker(c,0xffea174c,iconAlpha*mm,0);
   c.restore();
  }
  c.restore();
 }
 // Java port of Rootless SpeakerGlyph.kt; same body, mask, arc geometry and volume thresholds.
 private final Path speakerBody=new Path(),speakerCut=new Path();
 private boolean speakerReady;
 private void drawSpeaker(Canvas c,int tint,float opacity,float volume){
  if(opacity<=.001f)return;
  if(!speakerReady){
   speakerBody.moveTo(-11.1f,-5f);speakerBody.cubicTo(-12.4f,-5f,-13f,-4.1f,-13f,-2.8f);
   speakerBody.lineTo(-13f,2.8f);speakerBody.cubicTo(-13f,4.1f,-12.4f,5f,-11.1f,5f);
   speakerBody.lineTo(-7.3f,5f);speakerBody.lineTo(-.9f,10.1f);
   speakerBody.cubicTo(.6f,11.3f,2f,10.4f,2f,8.6f);speakerBody.lineTo(2f,-8.6f);
   speakerBody.cubicTo(2f,-10.4f,.6f,-11.3f,-.9f,-10.1f);speakerBody.lineTo(-7.3f,-5f);speakerBody.close();
   speakerCut.moveTo(-15f,-10f);speakerCut.lineTo(-11f,-14f);speakerCut.lineTo(14f,10f);speakerCut.lineTo(10f,14f);speakerCut.close();speakerReady=true;
  }
  boolean silent=volume<.015f;
  float a1=clamp((volume-.015f)/.08f),a2=clamp((volume-.28f)/.23f),a3=clamp((volume-.65f)/.24f);
  float end=silent?12.3f:2f+5.4f*a1+4.4f*a2+4.4f*a3;
  c.save();c.scale(.72f,.72f);c.translate(-(-13f+end)*.5f,0f);
  color(tint,opacity);paint.setStyle(Paint.Style.FILL);
  if(silent){
   c.save();c.clipOutPath(speakerCut);c.drawPath(speakerBody,paint);c.restore();
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.6f);paint.setStrokeCap(Paint.Cap.ROUND);c.drawLine(-12f,-11f,11f,11f,paint);
  }else{
   c.drawPath(speakerBody,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.25f);paint.setStrokeCap(Paint.Cap.ROUND);
   color(tint,opacity*a1);c.drawArc(-3f,-5.5f,7f,5.5f,-46f,92f,false,paint);
   color(tint,opacity*a2);c.drawArc(-7.4f,-9.9f,11.4f,9.9f,-46f,92f,false,paint);
   color(tint,opacity*a3);c.drawArc(-11.8f,-14.3f,15.8f,14.3f,-46f,92f,false,paint);
  }
  paint.setStyle(Paint.Style.FILL);c.restore();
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
  if(opening&&reveal>.02f&&reveal<.98f)openingFrames++;
  if(opening&&reveal>=.98f){android.util.Log.i("ViOS","Opening motion frames: "+openingFrames);opening=false;}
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
 void dispose(){disposed=true;closeDone=null;lastFrame=0;}
}
