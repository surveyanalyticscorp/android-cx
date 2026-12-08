package com.qpcx.retailapp.view.activities;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.qpcx.retailapp.R;
import com.questionpro.cxlib.CXConstants;
import com.questionpro.cxlib.QuestionProCX;
import com.questionpro.cxlib.enums.ConfigType;
import com.questionpro.cxlib.enums.DataCenter;
import com.questionpro.cxlib.interfaces.IQuestionProCallback;
import com.questionpro.cxlib.model.TouchPoint;

import java.util.HashMap;
//import com.questionpro.cxlib.model.Type;

public class ShoppingCartActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_shopping_cart);

        Button button = findViewById(R.id.launch_survey);
        button.setText("notification_test");
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //TouchPoint touchPoint = new TouchPoint.Builder(ConfigType.INTERCEPT, DataCenter.US).build();
                //QuestionProCX.getInstance().init(ShoppingCartActivity.this, touchPoint);
                //QuestionProCX.getInstance().launchFeedbackSurvey(13026667);

                //QuestionProCX.getInstance().setScreenVisited("test");*/

                // Android 13+: the host app owns the notification permission, not the SDK
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ShoppingCartActivity.this,
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(ShoppingCartActivity.this,
                            new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
                    return;
                }
                HashMap<String, String> cutVars = new HashMap<>();
                cutVars.put("email", "sample@gmail.com");
                cutVars.put("mobile", "12345678922");
                QuestionProCX.getInstance().setDataMappings(cutVars);
                QuestionProCX.getInstance().onNotificationEvent(ShoppingCartActivity.this, "notification_test");
            }
        });

        Button buttonOne = findViewById(R.id.launch_survey_one);
        buttonOne.setText("OBDNoAsistido");
        buttonOne.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HashMap<String, String> cutVars= new HashMap<>();
                cutVars.put("Name","Dattaaaa");
                cutVars.put("email","sample@gmail.com");
                cutVars.put("Mobile","12345678922");
                QuestionProCX.getInstance().setDataMappings(cutVars);

                QuestionProCX.getInstance().setScreenVisited("OBDNoAsistido");
            }
        });

        QuestionProCX.getInstance().getSurveyUrl(new IQuestionProCallback() {
            @Override
            public void getSurveyUrl(String surveyUrl) {
                Log.d("Datta","Survey URL: "+surveyUrl);
            }
        });
    }


    private void closeSurveyWindow(){
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                QuestionProCX.getInstance().closeSurveyWindow();
            }
        }, 10000);
    }
}
