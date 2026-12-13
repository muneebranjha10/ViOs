package dev.edgevolume.universal;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
final class EdgeView extends View {
 interface Listener {void onDrag(float level);void onMute();void onTouching(boolean touching);}
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path body=new Path(),icon=new Path(),clip=new Path();
 private final RectF track=new RectF(),fill=new RectF(),arc=new RectF();
 private final float density;private final Listener listener;
 private final boolean right;private boolean dragging,iconTap,muted,expandedTarget;
 private float reveal,widthMix,level,targetLevel,downY;
 private ValueAnimator revealAnim,widthAnim,levelAnim;
 EdgeView(Context c,boolean right,Listener listener){super(c);this.right=right;this.listener=listener;density=getResources().getDisplayMetrics().density;setLayerType(View.LAYER_TYPE_HARDWARE,null);setContentDescription("Media volume slider");}
 private float dp(float v){return v*density;}
 private float clamp(float v){return Math.max(0,Math.min(1,v));}
 private float span(){return Math.min(dp(190),getHeight()-dp(48));}
 private float top(){return (getHeight()-span())/2f;}
 private float bodyWidth(){return dp(29+31*widthMix);}
 void setLevel(float v,boolean m,boolean animate){v=clamp(v);muted=m;targetLevel=v;if(levelAnim!=null)levelAnim.cancel();if(!animate){level=v;invalidate();return;}levelAnim=ValueAnimator.ofFloat(level,v);levelAnim.setDuration(125);levelAnim.setInterpolator(new PathInterpolator(.2f,0,.2f,1));levelAnim.addUpdateListener(a->{level=(float)a.getAnimatedValue();invalidate();});levelAnim.start();}
 void expand(boolean expanded){if(expandedTarget==expanded)return;expandedTarget=expanded;if(widthAnim!=null)widthAnim.cancel();widthAnim=ValueAnimator.ofFloat(widthMix,expanded?1f:0f);widthAnim.setDuration(250);widthAnim.setInterpolator(new PathInterpolator(.2f,.8f,.2f,1));widthAnim.addUpdateListener(a->{widthMix=(float)a.getAnimatedValue();invalidate();});widthAnim.start();}
 void reveal(boolean show,Runnable finished){if(revealAnim!=null)revealAnim.cancel();revealAnim=ValueAnimator.ofFloat(reveal,show?1f:0f);revealAnim.setDuration(show?310:250);revealAnim.setInterpolator(new PathInterpolator(.23f,.82f,.23f,1));revealAnim.addUpdateListener(a->{reveal=(float)a.getAnimatedValue();invalidate();});if(finished!=null)revealAnim.addListener(new android.animation.AnimatorListenerAdapter(){boolean cancelled;@Override public void onAnimationCancel(android.animation.Animator a){cancelled=true;}@Override public void onAnimationEnd(android.animation.Animator a){if(!cancelled)finished.run();}});revealAnim.start();}
 @Override protected void onDraw(Canvas c){super.onDraw(c);if(reveal<.002f||span()<=0)return;c.save();if(right){c.translate(getWidth(),0);c.scale(-1,1);}c.scale(reveal,1);float t=top(),b=t+span(),w=bodyWidth(),shoulder=dp(35),bend=dp(19);body.reset();body.moveTo(0,t-shoulder);body.cubicTo(0,t-dp(9),w,t-dp(8),w,t+bend);body.lineTo(w,b-bend);body.cubicTo(w,b+dp(8),0,b+dp(9),0,b+shoulder);body.close();paint.setColor(Color.BLACK);c.drawPath(body,paint);track.set(dp(7),t+dp(5),w-dp(7),b-dp(5));float radius=track.width()/2;paint.setColor(0xff414141);c.drawRoundRect(track,radius,radius,paint);
 if(level>.001f&&!muted){clip.reset();clip.addRoundRect(track,radius,radius,Path.Direction.CW);c.save();c.clipPath(clip);float fy=track.bottom-track.height()*clamp(level);fill.set(track.left,fy,track.right,Math.max(track.bottom,fy+2*radius));paint.setColor(0xfffafafa);c.drawRoundRect(fill,radius,radius,paint);c.restore();}
 if(widthMix>.25f){float cx=track.centerX(),cy=track.bottom-dp(17);c.save();c.translate(cx,cy);if(right)c.scale(-1,1);c.scale(density,density);paint.setColor(muted||targetLevel==0?0xffed174c:level>.16f?0xff333333:0xffe7e7e7);paint.setAlpha((int)(255*clamp((widthMix-.25f)/.5f)));icon.reset();icon.moveTo(-8,-3);icon.lineTo(-5,-3);icon.lineTo(0,-7);icon.lineTo(0,7);icon.lineTo(-5,3);icon.lineTo(-8,3);icon.close();c.drawPath(icon,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f);paint.setStrokeCap(Paint.Cap.ROUND);if(muted||targetLevel==0)c.drawLine(-7,-7,7,7,paint);else{arc.set(-4,-5,6,5);c.drawArc(arc,-55,110,false,paint);arc.set(-7,-8,10,8);c.drawArc(arc,-50,100,false,paint);}paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);c.restore();}c.restore();}
 @Override public boolean onTouchEvent(MotionEvent e){float x=right?getWidth()-e.getX():e.getX(),y=e.getY();switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:if(reveal<.5f||x>bodyWidth()*reveal||y<top()||y>top()+span())return false;dragging=true;downY=y;iconTap=widthMix>.5f&&y>top()+span()-dp(35);listener.onTouching(true);expand(true);return true;case MotionEvent.ACTION_MOVE:if(!dragging)return false;if(Math.abs(y-downY)>dp(6))iconTap=false;if(!iconTap)listener.onDrag(clamp((top()+span()-dp(5)-y)/(span()-dp(10))));return true;case MotionEvent.ACTION_UP:if(!dragging)return false;if(iconTap){listener.onMute();performClick();}else listener.onDrag(clamp((top()+span()-dp(5)-y)/(span()-dp(10))));dragging=false;listener.onTouching(false);return true;case MotionEvent.ACTION_CANCEL:dragging=false;listener.onTouching(false);return true;default:return false;}}
 @Override public boolean performClick(){super.performClick();return true;}
 void dispose(){if(revealAnim!=null)revealAnim.cancel();if(widthAnim!=null)widthAnim.cancel();if(levelAnim!=null)levelAnim.cancel();}
}
