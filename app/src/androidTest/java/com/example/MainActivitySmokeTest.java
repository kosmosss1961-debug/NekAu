package com.example;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import org.drinkless.tdlib.Client;
import org.drinkless.tdlib.TdApi;

/** Smoke tests intended to run on an API-19 emulator, including native TDLib. */
public class MainActivitySmokeTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public MainActivitySmokeTest() {
        super("com.aistudio.nekoayu.kxmptz", MainActivity.class);
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        setActivityInitialTouchMode(false);
    }

    public void testLaunchShowsNekoAyu() {
        MainActivity activity = getActivity();
        getInstrumentation().waitForIdleSync();
        assertTrue("NekoAyu title is missing", hasText(activity.getWindow().getDecorView(), "NekoAyu"));
    }

    public void testProxyScreenOpens() {
        final MainActivity activity = getActivity();
        getInstrumentation().waitForIdleSync();
        final Button proxyButton = findButton(activity.getWindow().getDecorView(), "Прокси и VPN");
        assertNotNull("Proxy button is missing", proxyButton);
        getInstrumentation().runOnMainSync(new Runnable() {
            @Override
            public void run() {
                proxyButton.performClick();
            }
        });
        getInstrumentation().waitForIdleSync();
        assertTrue("Proxy screen did not open", hasText(activity.getWindow().getDecorView(), "Системный VPN"));
    }

    public void testTdLibNativeLibraryLoads() throws Exception {
        TdApi.OptionValue version = Client.execute(new TdApi.GetOption("version"));
        assertTrue("TDLib did not return a version string", version instanceof TdApi.OptionValueString);
    }

    private static boolean hasText(View root, String expected) {
        if (root instanceof TextView) {
            CharSequence text = ((TextView) root).getText();
            if (text != null && text.toString().contains(expected)) return true;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasText(group.getChildAt(i), expected)) return true;
            }
        }
        return false;
    }

    private static Button findButton(View root, String expected) {
        if (root instanceof Button) {
            CharSequence text = ((Button) root).getText();
            if (text != null && text.toString().contains(expected)) return (Button) root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                Button result = findButton(group.getChildAt(i), expected);
                if (result != null) return result;
            }
        }
        return null;
    }
}
