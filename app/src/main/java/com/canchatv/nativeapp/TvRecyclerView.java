package com.canchatv.nativeapp;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

// Lista pensada para el mando: el elemento enfocado queda siempre visible y centrado,
// sin saltos al llegar a los bordes.
public class TvRecyclerView extends RecyclerView {

    public TvRecyclerView(Context context) {
        super(context);
    }

    public TvRecyclerView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public TvRecyclerView(Context context, @Nullable AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }

    @Override
    public boolean requestChildRectangleOnScreen(View child, Rect rectangle, boolean immediate) {
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (height <= 0) {
            return super.requestChildRectangleOnScreen(child, rectangle, immediate);
        }

        int margin = (int) (getResources().getDisplayMetrics().density * 24);
        int top = child.getTop() - getPaddingTop();
        int bottom = child.getBottom() - getPaddingTop();

        if (top >= margin && bottom <= height - margin) {
            return false;
        }

        int target = (height - child.getHeight()) / 2;
        int dy = top - target;
        if (immediate) {
            scrollBy(0, dy);
        } else {
            smoothScrollBy(0, dy);
        }
        return true;
    }
}
