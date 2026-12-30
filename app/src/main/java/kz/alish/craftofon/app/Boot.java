package kz.alish.craftofon.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** После перезагрузки телефон снова ждёт звонков. */
public class Boot extends BroadcastReceiver {
	@Override
	public void onReceive(Context c, Intent i) {
		if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
		Phone p = Phone.get(c);
		if (!p.name().isEmpty() && p.background()) PhoneService.start(c);
	}
}
