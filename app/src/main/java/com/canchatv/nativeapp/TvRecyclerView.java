package com.canchatv.nativeapp;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewParent;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

// Lista pensada para el mando: solo se mueve lo justo para que la fila enfocada
// quede a la vista, asi el scroll baja al ritmo que baja el mando.
public class TvRecyclerView extends RecyclerView {

    private final Rect box = new Rect();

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

        int margin = (int) (getResources().getDisplayMetrics().density * 16);
        // Si la fila es mas alta que la pantalla se vigila el boton enfocado.
        View target = row.getHeight() > height ? child : row;
        target.getDrawingRect(box);
        offsetDescendantRectToMyCoords(target, box);
        int top = box.top - getPaddingTop();
        int bottom = box.bottom - getPaddingTop();

        int dy = 0;
        if (top < margin) {
            dy = top - margin;
        } else if (bottom > height - margin) {
            dy = bottom - (height - margin);
        }
        if (dy == 0) {
            return false;
        }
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
