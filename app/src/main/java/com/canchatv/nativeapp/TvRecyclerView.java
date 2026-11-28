package com.canchatv.nativeapp;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewParent;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

// Lista pensada para el mando: la fila enfocada queda centrada y quieta,
// aunque el foco se mueva entre los botones de senal de esa misma fila.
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
        View row = rowOf(child);
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (row == null || height <= 0) {
            return super.requestChildRectangleOnScreen(child, rectangle, immediate);
        }

        int margin = (int) (getResources().getDisplayMetrics().density * 20);
        int top = row.getTop() - getPaddingTop();
        int bottom = row.getBottom() - getPaddingTop();

        if (top >= margin && bottom <= height - margin) {
            return false;
        }

        int dy = top - (height - row.getHeight()) / 2;
        if (immediate) {
            scrollBy(0, dy);
        } else {
            smoothScrollBy(0, dy);
        }
        return true;
    }

    // Fila de la lista a la que pertenece la vista enfocada.
    private View rowOf(View child) {
        View current = child;
        ViewParent parent = current.getParent();
        while (parent instanceof View && parent != this) {
            current = (View) parent;
            parent = current.getParent();
        }
        return parent == this ? current : null;
    }
}
