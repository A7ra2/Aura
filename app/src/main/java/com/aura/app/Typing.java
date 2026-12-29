package com.aura.app;

import android.widget.TextView;

/** Reveals a new reply a few letters at a time, and keeps going after the screen is redrawn. */
final class Typing {
    static void run(MainActivity a, TextView view, CharSequence full, Chat.Msg m) {
        final int step = Math.max(1, full.length() / 120);
        view.setText(full.subSequence(0, Math.min(m.typed, full.length())));
        view.post(new Runnable() {
            @Override public void run() {
                if (!view.isAttachedToWindow() || m.typed < 0) return;
                // only follow the text if the reader has not scrolled up
                boolean follow = a.body.getHeight() - a.scroll.getScrollY() - a.scroll.getHeight() < a.dp(96);
                m.typed = Math.min(full.length(), m.typed + step);
                view.setText(full.subSequence(0, m.typed) + " ▍");
                if (follow) view.post(() -> a.scroll.scrollTo(0, Math.max(0, a.body.getHeight() - a.scroll.getHeight())));
                if (m.typed < full.length()) view.postDelayed(this, 16);
                else {
                    view.setText(full);
                    m.typed = -1;
                    view.setTextIsSelectable(true);
                }
            }
        });
    }
}
