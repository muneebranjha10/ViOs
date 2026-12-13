package dev.edgevolume.universal;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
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
 private ValueAnimator revealAnim,widthAnim,levelAnim,muteAnim;
 EdgeView(Context c,boolean right,Listener listener){
  super(c);this.right=right;this.listener=listener;density=getResources().getDisplayMetrics().density;
  setContentDescription("Media volume slider");
 }
 private float dp(float v){return v*density;}
 private float clamp(float v){return Math.max(0,Math.min(1,v));}
 private float lerp(float a,float b,float f){return a+(b-a)*f;}
 private float span(){return Math.min(dp(190),Math.max(0,getHeight()-dp(64)));}
 private float top(){return (getHeight()-span())*.5f;}
 private float bodyWidth(float mix){return dp(24+30*mix);}
 private float trackInset(float mix){return dp(6+2*mix);}
 private float fraction(MotionEvent e){return clamp((top()+span()-dp(5)-e.getY())/Math.max(1,span()-dp(10)));}
 private ValueAnimator motion(float from,float to,long duration,PathInterpolator easing,ValueAnimator.AnimatorUpdateListener listener){
  ValueAnimator a=ValueAnimator.ofFloat(from,to);a.setDuration(duration);a.setInterpolator(easing);a.addUpdateListener(listener);return a;
 }
 void setLevel(float v,boolean m,boolean animate){
  targetLevel=clamp(v);muted=m;float to=m?0:targetLevel,mt=m?1:0;
  if(levelAnim!=null)levelAnim.cancel();if(muteAnim!=null)muteAnim.cancel();
  if(!animate){level=to;muteMix=mt;invalidate();return;}
  levelAnim=motion(level,to,190,new PathInterpolator(.22f,.72f,.28f,1),a->{level=(float)a.getAnimatedValue();postInvalidateOnAnimation();});
  muteAnim=motion(muteMix,mt,200,new PathInterpolator(.2f,0,.2f,1),a->{muteMix=(float)a.getAnimatedValue();postInvalidateOnAnimation();});
  levelAnim.start();muteAnim.start();
 }
 void expand(boolean expanded){
  if(expandedTarget==expanded)return;expandedTarget=expanded;
  if(widthAnim!=null)widthAnim.cancel();
  widthAnim=motion(widthMix,expanded?1:0,expanded?300:220,new PathInterpolator(.25f,.78f,.22f,1),a->{widthMix=(float)a.getAnimatedValue();postInvalidateOnAnimation();});
  widthAnim.start();
 }
 void reveal(boolean show,Runnable finished){
  if(revealAnim!=null)revealAnim.cancel();
  revealAnim=motion(reveal,show?1:0,show?270:260,show?new PathInterpolator(.18f,.75f,.25f,1):new PathInterpolator(.4f,0,.32f,1),a->{reveal=(float)a.getAnimatedValue();postInvalidateOnAnimation();});
  if(finished!=null)revealAnim.addListener(new AnimatorListenerAdapter(){
   boolean cancelled;
   @Override public void onAnimationCancel(Animator a){cancelled=true;}
   @Override public void onAnimationEnd(Animator a){if(!cancelled)finished.run();}
  });
  revealAnim.start();
 }
 private void shape(float w,float mix){
  float t=top(),b=t+span(),shoulder=dp(28+5*mix),bend=dp(13+8*mix);
  body.reset();body.moveTo(0,t-shoulder);
  body.cubicTo(0,t-shoulder*.30f,w*.04f,t-shoulder*.12f,w*.52f,t-dp(5));
  body.cubicTo(w*.85f,t+dp(1),w,t+dp(8),w,t+bend);
  body.lineTo(w,b-bend);
  body.cubicTo(w,b-dp(8),w*.85f,b-dp(1),w*.52f,b+dp(5));
  body.cubicTo(w*.04f,b+shoulder*.12f,0,b+shoulder*.30f,0,b+shoulder);
  body.close();
 }
 private void color(int color,float opacity){paint.setColor(color);paint.setAlpha(Math.round(Color.alpha(color)*clamp(opacity)));}
 private void capsule(Canvas c,float r,float mix,float vol,float mm,float opacity,boolean ghost){
  if(r<.003f||opacity<=0)return;
  c.save();c.scale(r,1);
  float w=bodyWidth(mix),t=top(),b=t+span(),inset=trackInset(mix);
  shape(w,mix);color(Color.BLACK,opacity);c.drawPath(body,paint);
  track.set(inset,t+dp(5),w-inset,b-dp(5));
  float rad=track.width()*.5f;
  color(0xff424242,opacity);c.drawRoundRect(track,rad,rad,paint);
  float amount=clamp(vol);
  if(amount>.001f){
   float h=track.height()*amount;
   float rr=Math.min(rad,h*.5f);
   fill.set(track.left,track.bottom-h,track.right,track.bottom);
   color(0xfffafafa,opacity);c.drawRoundRect(fill,rr,rr,paint);
  }
  float iconAlpha=clamp((mix-.35f)/.5f)*opacity*clamp((r-.20f)/.55f);
  if(iconAlpha>.002f){
   c.save();c.translate(track.centerX(),track.bottom-dp(17));if(right)c.scale(-1,1);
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
  icon.reset();icon.moveTo(-8,-3);icon.lineTo(-5,-3);icon.lineTo(0,-7);icon.quadTo(1,-7,1,-5);icon.lineTo(1,5);icon.quadTo(1,7,0,7);icon.lineTo(-5,3);icon.lineTo(-8,3);icon.close();c.drawPath(icon,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f);paint.setStrokeCap(Paint.Cap.ROUND);
  if(silent)c.drawLine(-7,-7,7,7,paint);
  else{arc.set(-4,-5,6,5);c.drawArc(arc,-55,110,false,paint);arc.set(-7,-8,10,8);c.drawArc(arc,-50,100,false,paint);}
  paint.setStyle(Paint.Style.FILL);
 }
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);if(span()<=0)return;
  if(!drawn){previousReveal=reveal;previousWidth=widthMix;previousLevel=level;previousMute=muteMix;drawn=true;}
  c.save();if(right){c.translate(getWidth(),0);c.scale(-1,1);}
  // Short temporal exposure: three velocity-dependent samples, not a permanent blur.
  float velocity=Math.abs(reveal-previousReveal)+Math.abs(widthMix-previousWidth)+Math.abs(level-previousLevel);
  if(velocity>.012f){
   float intensity=clamp(velocity*5f);
   for(int i=3;i>=1;i--){
    float f=i/4f;
    capsule(c,lerp(reveal,previousReveal,f),lerp(widthMix,previousWidth,f),lerp(level,previousLevel,f),lerp(muteMix,previousMute,f),intensity*.13f,true);
   }
  }
  capsule(c,reveal,widthMix,level,muteMix,1,false);
  c.restore();
  previousReveal=reveal;previousWidth=widthMix;previousLevel=level;previousMute=muteMix;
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
 void dispose(){if(revealAnim!=null)revealAnim.cancel();if(widthAnim!=null)widthAnim.cancel();if(levelAnim!=null)levelAnim.cancel();if(muteAnim!=null)muteAnim.cancel();}
}
