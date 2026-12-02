package com.armatura.widgetlab;
import android.content.*;
// после перезагрузки сразу готовит виджеты и службы, чтобы они не ждали запуска приложения
public class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Draw.refresh(c); }
}
