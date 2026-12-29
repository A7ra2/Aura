package com.aura.app;

import android.text.Editable;
import android.text.TextWatcher;

final class SimpleWatcher implements TextWatcher {
    private final Listener listener;
    interface Listener { void changed(String text); }
    SimpleWatcher(Listener listener) { this.listener = listener; }
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
    public void onTextChanged(CharSequence s, int start, int before, int count) { listener.changed(s.toString()); }
    public void afterTextChanged(Editable e) {}
}
