package com.example.quicklauncher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/**
 * Root container that makes the app drawer follow the finger:
 * swipe up on the home screen opens it, swipe down (when the list is at the top) closes it.
 * Swiping down on the home screen can also open the notification shade.
 */
public class SwipeRoot extends FrameLayout {

    public interface Host {
        /** p = 0 (home) .. 1 (drawer fully open) */
        void onProgress(float p);
        void onSettled(boolean open);
        boolean canCloseDrag(float rawY);
        boolean notifSwipeEnabled();
        void onSwipeDownHome();
        void onLongPressHome();
        float animScale();
    }

    private static final int MODE_NONE = 0, MODE_DRAG = 1, MODE_NOTIF = 2;

    private Host host;
    private float progress = 0f;
    private ValueAnimator anim;
    private float animTarget = 0f;
    private final int slop;
    private final float density;
    private float downX, downY, dragStartY, dragBase;
    private int mode = MODE_NONE;
    private VelocityTracker vt;
    private boolean longPressArmed;

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            if (longPressArmed && mode == MODE_NONE && progress <= 0.001f && host != null) {
                longPressArmed = false;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                host.onLongPressHome();
            }
        }
    };

    public SwipeRoot(Context c) { this(c, null); }

    public SwipeRoot(Context c, AttributeSet a) {
        super(c, a);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        density = c.getResources().getDisplayMetrics().density;
    }

    public void setHost(Host h) { host = h; }

    public boolean isDrawerShown() {
        return progress > 0.001f || (anim != null && anim.isRunning() && animTarget > 0.5f);
    }

    public void openDrawer() { animateTo(1f); }
    public void closeDrawer() { animateTo(0f); }

    public void snapClosed() {
        cancelAnim();
        setProgress(0f);
        if (host != null) host.onSettled(false);
    }

    // ------------------------------------------------------------ touch

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                mode = MODE_NONE;
                resetTracker();
                vt.addMovement(ev);
                if (anim != null && anim.isRunning()) {
                    // The user grabbed the drawer while it was animating.
                    cancelAnim();
                    beginDrag(ev.getY());
                    return true;
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(ev);
                return maybeStartDrag(ev);
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode == MODE_NONE) recycleTracker();
                return false;
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (vt == null) { vt = VelocityTracker.obtain(); }
        vt.addMovement(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (mode == MODE_NONE) {
                    downX = ev.getX();
                    downY = ev.getY();
                    longPressArmed = true;
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode == MODE_NONE) {
                    float mx = ev.getX() - downX, my = ev.getY() - downY;
                    if (Math.hypot(mx, my) > slop) cancelHomeLongPress();
                    maybeStartDrag(ev);
                }
                if (mode == MODE_DRAG && getHeight() > 0) {
                    float p = dragBase - (ev.getY() - dragStartY) / getHeight();
                    setProgress(clamp(p));
                }
                return true;
            case MotionEvent.ACTION_UP:
                cancelHomeLongPress();
                if (mode == MODE_DRAG) {
                    vt.computeCurrentVelocity(1000);
                    float vy = vt.getYVelocity();
                    float th = 700f * density;
                    float target;
                    if (vy < -th) target = 1f;
                    else if (vy > th) target = 0f;
                    else target = progress >= 0.5f ? 1f : 0f;
                    animateTo(target);
                } else if (mode == MODE_NOTIF && host != null) {
                    vt.computeCurrentVelocity(1000);
                    if (ev.getY() - downY > 70f * density || vt.getYVelocity() > 900f * density) {
                        host.onSwipeDownHome();
                    }
                }
                mode = MODE_NONE;
                recycleTracker();
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelHomeLongPress();
                if (mode == MODE_DRAG) animateTo(progress >= 0.5f ? 1f : 0f);
                mode = MODE_NONE;
                recycleTracker();
                return true;
            default:
                return true;
        }
    }

    private boolean maybeStartDrag(MotionEvent ev) {
        if (mode != MODE_NONE) return true;
        float dy = ev.getY() - downY;
        float dx = ev.getX() - downX;
        if (Math.abs(dy) <= slop || Math.abs(dy) <= Math.abs(dx)) return false;
        if (progress <= 0.001f) {
            if (dy < 0) { beginDrag(ev.getY()); return true; }
            if (host != null && host.notifSwipeEnabled()) {
                mode = MODE_NOTIF;
                cancelHomeLongPress();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
        } else if (progress >= 0.999f) {
            if (dy > 0 && host != null && host.canCloseDrag(ev.getRawY())) {
                beginDrag(ev.getY());
                return true;
            }
        }
        return false;
    }

    private void beginDrag(float y) {
        mode = MODE_DRAG;
        dragStartY = y;
        dragBase = progress;
        cancelHomeLongPress();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
    }

    private void cancelHomeLongPress() {
        longPressArmed = false;
        removeCallbacks(longPress);
    }

    private void resetTracker() {
        if (vt != null) vt.recycle();
        vt = VelocityTracker.obtain();
    }

    private void recycleTracker() {
        if (vt != null) { vt.recycle(); vt = null; }
    }

    // ------------------------------------------------------------ animation

    private void animateTo(final float target) {
        cancelAnim();
        animTarget = target;
        if (Math.abs(progress - target) < 0.001f) {
            setProgress(target);
            if (host != null) host.onSettled(target >= 0.5f);
            return;
        }
        float scale = host != null ? host.animScale() : 1f;
        anim = ValueAnimator.ofFloat(progress, target);
        anim.setDuration((long) ((170 + 190 * Math.abs(target - progress)) * scale));
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                setProgress((Float) a.getAnimatedValue());
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override public void onAnimationCancel(Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(Animator a) {
                if (cancelled) return;
                setProgress(target);
                if (host != null) host.onSettled(target >= 0.5f);
            }
        });
        anim.start();
    }

    private void cancelAnim() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    private void setProgress(float p) {
        progress = p;
        if (host != null) host.onProgress(p);
    }

    private static float clamp(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnim();
        cancelHomeLongPress();
        super.onDetachedFromWindow();
    }
}
