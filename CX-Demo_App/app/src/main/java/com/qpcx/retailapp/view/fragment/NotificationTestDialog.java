package com.qpcx.retailapp.view.fragment;

import android.Manifest;
import android.annotation.SuppressLint;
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
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.fragment.app.DialogFragment;

import com.qpcx.retailapp.R;
import com.qpcx.retailapp.view.activities.ECartHomeActivity;
import com.questionpro.cxlib.CXPush;
import com.questionpro.cxlib.QuestionProCX;

import java.util.HashMap;
import java.util.Map;

/** Dialog to simulate a survey push (now or delayed) carrying a fixed event_name. */
public class NotificationTestDialog extends DialogFragment {

	private static final String EVENT_NAME = "employee_index";
	private static final int NOTIFICATION_PERMISSION_REQUEST = 1;
	private static final String EXTRA_PROVIDER_STYLE = "provider_style";
	private static final String PROVIDER_CHANNEL_ID = "demo_provider";
	private static final int PROVIDER_NOTIFICATION_ID = 4101;

	private RadioGroup mode;
	private EditText delay;
	private CheckBox providerStyle;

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
		providerStyle = view.findViewById(R.id.provider_style);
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
		boolean provider = providerStyle.isChecked();
		if (delaySeconds == 0) {
			post(appContext, provider);
		} else {
			schedule(appContext, delaySeconds * 1000, provider);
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
	private static void schedule(Context context, long delayMs, boolean provider) {
		AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
		PendingIntent fire = PendingIntent.getBroadcast(context, 0,
				new Intent(context, Receiver.class).putExtra(EXTRA_PROVIDER_STYLE, provider),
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
			post(context, intent.getBooleanExtra(EXTRA_PROVIDER_STYLE, false));
		}
	}

	private static void post(Context context, boolean providerStyle) {
		if (providerStyle) {
			postProviderStyle(context);
			return;
		}
		Map<String, String> data = new HashMap<>();
		data.put("event_name", EVENT_NAME);
		data.put("title", context.getString(R.string.notification_test_title));
		data.put("body", context.getString(R.string.notification_event_message, EVENT_NAME));
		QuestionProCX.getInstance().handlePush(context, data);
	}

	/**
	 * App-built notification. Its tap opens ECartHomeActivity with the event_name extra,
	 * which the activity hands to handleNotificationTap(Intent).
	 */
	@SuppressLint("MissingPermission") // guarded by areNotificationsEnabled(), which is false without POST_NOTIFICATIONS
	private static void postProviderStyle(Context context) {
		NotificationManagerCompat manager = NotificationManagerCompat.from(context);
		if (!manager.areNotificationsEnabled()) return;
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			context.getSystemService(NotificationManager.class).createNotificationChannel(
					new NotificationChannel(PROVIDER_CHANNEL_ID,
							context.getString(R.string.notification_provider_channel),
							NotificationManager.IMPORTANCE_HIGH));
		}
		Intent tap = new Intent(context, ECartHomeActivity.class)
				.putExtra(CXPush.EXTRA_EVENT_NAME, EVENT_NAME)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
						| Intent.FLAG_ACTIVITY_SINGLE_TOP);
		int flags = PendingIntent.FLAG_UPDATE_CURRENT;
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
		PendingIntent contentIntent = PendingIntent.getActivity(context, 0, tap, flags);
		manager.notify(PROVIDER_NOTIFICATION_ID, new NotificationCompat.Builder(context, PROVIDER_CHANNEL_ID)
				.setSmallIcon(R.drawable.app_icon)
				.setContentTitle(context.getString(R.string.notification_test_title))
				.setContentText(context.getString(R.string.notification_event_message, EVENT_NAME))
				.setPriority(NotificationCompat.PRIORITY_HIGH)
				.setAutoCancel(true)
				.setContentIntent(contentIntent)
				.build());
	}
}
