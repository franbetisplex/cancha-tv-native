package com.canchatv.nativeapp;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

public class TvRecyclerView extends RecyclerView {

    public TvRecyclerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        setPreserveFocusAfterLayout(true);
    }

    // Solo se fuerza la entrada en la lista cuando todavia no hay foco dentro.
    // Con foco dentro manda el comportamiento normal (si no, el foco volvia arriba).
    @Override
    public boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        if (getFocusedChild() != null) {
            return super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
        }
        View first = getChildAt(0);
        return first != null && first.requestFocus(direction, previouslyFocusedRect);
    }
}
