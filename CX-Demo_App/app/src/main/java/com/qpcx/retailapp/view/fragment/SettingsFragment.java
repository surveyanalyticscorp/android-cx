/*
 * Copyright 2013 Priboi Tiberiu
 * Copyright 2013 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.qpcx.retailapp.view.fragment;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.fragment.app.Fragment;
import androidx.core.view.GravityCompat;
import androidx.appcompat.widget.Toolbar;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.qpcx.retailapp.R;
import com.qpcx.retailapp.util.PreferenceHelper;
import com.qpcx.retailapp.view.activities.ECartHomeActivity;

import java.util.concurrent.atomic.AtomicInteger;

// TODO: Auto-generated Javadoc
/**
 * Fragment that appears in the "content_frame", shows a animal.
 */
public class SettingsFragment extends Fragment {

	private static final String NOTIFICATION_CHANNEL_ID = "cx_test";
	private static final int NOTIFICATION_PERMISSION_REQUEST = 1;
	private static final AtomicInteger NEXT_NOTIFICATION_ID =
			new AtomicInteger((int) SystemClock.elapsedRealtime());

	private TextView submitLog;
	private Toolbar mToolbar;

	/**
	 * Instantiates a new settings fragment.
	 */
	public SettingsFragment() {
		// Empty constructor required for fragment subclasses
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * android.support.v4.app.Fragment#onCreateView(android.view.LayoutInflater,
	 * android.view.ViewGroup, android.os.Bundle)
	 */
	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container,
			Bundle savedInstanceState) {
		View rootView = inflater.inflate(R.layout.frag_settings, container,
				false);

		getActivity().setTitle("About App");

		mToolbar = (Toolbar) rootView.findViewById(R.id.htab_toolbar);
		if (mToolbar != null) {
			((ECartHomeActivity) getActivity()).setSupportActionBar(mToolbar);
		}

		if (mToolbar != null) {
			((ECartHomeActivity) getActivity()).getSupportActionBar()
					.setDisplayHomeAsUpEnabled(true);

			mToolbar.setNavigationIcon(R.drawable.ic_drawer);

		}

		mToolbar.setNavigationOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				((ECartHomeActivity) getActivity()).getmDrawerLayout()
						.openDrawer(GravityCompat.START);
			}
		});

		mToolbar.setTitleTextColor(Color.WHITE);

		submitLog = (TextView) rootView.findViewById(R.id.submit_log_txt);

		if (PreferenceHelper.getPrefernceHelperInstace().getBoolean(
				getActivity(), PreferenceHelper.SUBMIT_LOGS, true)) {

			submitLog.setText("Disable");
		} else {
			submitLog.setText("Enable");
		}

		EditText notificationText = rootView.findViewById(R.id.notification_text);
		rootView.findViewById(R.id.send_notification).setOnClickListener(
				v -> sendNotification(notificationText));

		/*rootView.findViewById(R.id.submit_log).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {

						if (PreferenceHelper.getPrefernceHelperInstace()
								.getBoolean(getActivity(),
										PreferenceHelper.SUBMIT_LOGS, true)) {
							PreferenceHelper
									.getPrefernceHelperInstace()
									.setBoolean(getActivity(),
											PreferenceHelper.SUBMIT_LOGS, false);

							submitLog.setText("Disable");
						} else {
							PreferenceHelper.getPrefernceHelperInstace()
									.setBoolean(getActivity(),
											PreferenceHelper.SUBMIT_LOGS, true);
							submitLog.setText("Enable");
						}

					}
				});

		rootView.setFocusableInTouchMode(true);
		rootView.requestFocus();
		rootView.setOnKeyListener(new View.OnKeyListener() {

			@Override
			public boolean onKey(View v, int keyCode, KeyEvent event) {

				if (event.getAction() == KeyEvent.ACTION_UP
						&& keyCode == KeyEvent.KEYCODE_BACK) {

					Utils.switchContent(R.id.frag_container,
							Utils.HOME_FRAGMENT,
							((ECartHomeActivity) (getContext())),
							AnimationType.SLIDE_UP);

				}
				return true;
			}
		});

		rootView.findViewById(R.id.picasso).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {
						Intent browserIntent = new Intent(Intent.ACTION_VIEW,
								Uri.parse("https://github.com/square/picasso"));
						startActivity(browserIntent);

					}
				});

		rootView.findViewById(R.id.acra).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {
						Intent browserIntent = new Intent(Intent.ACTION_VIEW,
								Uri.parse("https://github.com/ACRA/acra"));
						startActivity(browserIntent);

					}
				});

		rootView.findViewById(R.id.pull_zoom_view).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {
						Intent browserIntent = new Intent(
								Intent.ACTION_VIEW,
								Uri.parse("https://github.com/Frank-Zhu/PullZoomView"));
						startActivity(browserIntent);

					}
				});

		rootView.findViewById(R.id.list_buddies).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {
						Intent browserIntent = new Intent(
								Intent.ACTION_VIEW,
								Uri.parse("https://github.com/jpardogo/ListBuddies"));
						startActivity(browserIntent);

					}
				});

		rootView.findViewById(R.id.list_jazzy).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {
						Intent browserIntent = new Intent(
								Intent.ACTION_VIEW,
								Uri.parse("https://github.com/twotoasters/JazzyListView"));
						startActivity(browserIntent);

					}
				});

		rootView.findViewById(R.id.email_dev).setOnClickListener(
				new OnClickListener() {

					@Override
					public void onClick(View v) {
						final Intent emailIntent = new Intent(
								android.content.Intent.ACTION_SEND);
						emailIntent.setType("text/plain");
						emailIntent
								.putExtra(
										android.content.Intent.EXTRA_EMAIL,
										new String[] { "serveroverloadofficial@gmail.com" });
						emailIntent.putExtra(
								android.content.Intent.EXTRA_SUBJECT,
								"Hello There");
						emailIntent.putExtra(android.content.Intent.EXTRA_TEXT,
								"Add Message here");

						emailIntent.setType("message/rfc822");

						try {
							startActivity(Intent.createChooser(emailIntent,
									"Send email using..."));
						} catch (android.content.ActivityNotFoundException ex) {
							Toast.makeText(getActivity(),
									"No email clients installed.",
									Toast.LENGTH_SHORT).show();
						}

					}
				});*/

		return rootView;
	}

	private void sendNotification(EditText notificationText) {
		String eventName = notificationText.getText().toString().trim();
		if (eventName.isEmpty()) {
			notificationText.setError(getString(R.string.notification_event_required));
			return;
		}

		Context context = requireContext();
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
				&& context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
				!= PackageManager.PERMISSION_GRANTED) {
			requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
					NOTIFICATION_PERMISSION_REQUEST);
			return;
		}

		NotificationManager manager = (NotificationManager)
				context.getSystemService(Context.NOTIFICATION_SERVICE);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			manager.createNotificationChannel(new NotificationChannel(NOTIFICATION_CHANNEL_ID,
					getString(R.string.notification_test_title), NotificationManager.IMPORTANCE_DEFAULT));
		}

		int notificationId = NEXT_NOTIFICATION_ID.getAndIncrement();
		Intent intent = new Intent(context, ECartHomeActivity.class)
				.putExtra(ECartHomeActivity.EXTRA_EVENT_NAME, eventName)
				.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
						| Intent.FLAG_ACTIVITY_NEW_TASK);
		PendingIntent contentIntent = PendingIntent.getActivity(context, notificationId, intent,
				PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
		manager.notify(notificationId, new NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
				.setSmallIcon(R.drawable.ic_add_shopping_cart)
				.setContentTitle(getString(R.string.notification_test_title))
				.setContentText(getString(R.string.notification_event_message, eventName))
				.setContentIntent(contentIntent)
				.setAutoCancel(true)
				.build());
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
			@NonNull int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		View view = getView();
		if (requestCode == NOTIFICATION_PERMISSION_REQUEST && grantResults.length > 0
				&& grantResults[0] == PackageManager.PERMISSION_GRANTED && view != null) {
			sendNotification(view.findViewById(R.id.notification_text));
		}
	}

	public static Fragment newInstance() {
		// TODO Auto-generated method stub
		return new SettingsFragment();
	}
}
