package com.qpcx.retailapp.view.fragment;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.fragment.app.DialogFragment;

import com.qpcx.retailapp.R;
import com.qpcx.retailapp.view.activities.ECartHomeActivity;

import java.util.concurrent.atomic.AtomicInteger;

/** Dialog to post a test notification (now or delayed) carrying a fixed event_name. */
public class NotificationTestDialog extends DialogFragment {

	private static final String EVENT_NAME = "employee_index";
	private static final String NOTIFICATION_CHANNEL_ID = "cx_test";
	private static final int NOTIFICATION_PERMISSION_REQUEST = 1;
	private static final AtomicInteger NEXT_NOTIFICATION_ID =
			new AtomicInteger((int) SystemClock.elapsedRealtime());

	private RadioGroup mode;
	private EditText delay;

	@Override
	public void onCreate(@Nullable Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setStyle(STYLE_NORMAL, R.style.MyAppDialog);
	}

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
			@Nullable Bundle savedInstanceState) {
		View view = inflater.inflate(R.layout.dialog_notification_test, container, false);
		mode = view.findViewById(R.id.notification_mode);
		delay = view.findViewById(R.id.delay_seconds);
		mode.setOnCheckedChangeListener((group, id) -> delay.setEnabled(id == R.id.mode_delay));
		view.findViewById(R.id.cancel).setOnClickListener(v -> dismiss());
		view.findViewById(R.id.send).setOnClickListener(v -> send());
		return view;
	}

	@Override
	public void onStart() {
		super.onStart();
		if (getDialog() != null) {
			getDialog().setTitle(R.string.notification_dialog_title);
		}
	}

	private void send() {
		if (!isAdded() || getView() == null) return;
		long delaySeconds = 0;
		if (mode.getCheckedRadioButtonId() == R.id.mode_delay) {
			try {
				delaySeconds = Integer.parseInt(delay.getText().toString().trim());
			} catch (NumberFormatException e) {
				delaySeconds = -1;
			}
			if (delaySeconds < 0) {
				delay.setError(getString(R.string.notification_delay_invalid));
				return;
			}
		}

		Context context = requireContext();
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
				&& context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
				!= PackageManager.PERMISSION_GRANTED) {
			requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
					NOTIFICATION_PERMISSION_REQUEST);
			return;
		}

		Context appContext = context.getApplicationContext();
		if (delaySeconds == 0) {
			post(appContext);
		} else {
			schedule(appContext, delaySeconds * 1000);
		}
		dismiss();
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
			@NonNull int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		if (requestCode == NOTIFICATION_PERMISSION_REQUEST && grantResults.length > 0
				&& grantResults[0] == PackageManager.PERMISSION_GRANTED) {
			send();
		}
	}

	/** Alarm, not a Handler: it still fires if the app process is killed meanwhile. */
	private static void schedule(Context context, long delayMs) {
		AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
		PendingIntent fire = PendingIntent.getBroadcast(context, 0,
				new Intent(context, Receiver.class),
				PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
		long at = SystemClock.elapsedRealtime() + delayMs;
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
			alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, fire);
		} else { // ponytail: inexact if exact-alarm access was revoked; may drift
			alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, fire);
		}
	}

	public static class Receiver extends BroadcastReceiver {
		@Override
		public void onReceive(Context context, Intent intent) {
			post(context);
		}
	}

	private static void post(Context context) {
		NotificationManager manager = (NotificationManager)
				context.getSystemService(Context.NOTIFICATION_SERVICE);
		String title = context.getString(R.string.notification_test_title);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			manager.createNotificationChannel(new NotificationChannel(NOTIFICATION_CHANNEL_ID,
					title, NotificationManager.IMPORTANCE_DEFAULT));
		}

		int notificationId = NEXT_NOTIFICATION_ID.getAndIncrement();
		Intent intent = new Intent(context, ECartHomeActivity.class)
				.putExtra(ECartHomeActivity.EXTRA_EVENT_NAME, EVENT_NAME)
				.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
						| Intent.FLAG_ACTIVITY_NEW_TASK);
		PendingIntent contentIntent = PendingIntent.getActivity(context, notificationId, intent,
				PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
		manager.notify(notificationId, new NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
				.setSmallIcon(R.drawable.ic_add_shopping_cart)
				.setContentTitle(title)
				.setContentText(context.getString(R.string.notification_event_message, EVENT_NAME))
				.setContentIntent(contentIntent)
				.setAutoCancel(true)
				.build());
	}
}
