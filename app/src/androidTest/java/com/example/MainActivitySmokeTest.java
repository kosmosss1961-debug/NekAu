package com.example;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.drinkless.tdlib.Client;
import org.drinkless.tdlib.TdApi;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Smoke tests intended to run on an API-19 emulator, including native TDLib. */
@RunWith(AndroidJUnit4.class)
public class MainActivitySmokeTest {
    @Test
    public void launchShowsNekoAyu() {
        ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class);
        try {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity ->
                    assertTrue("NekoAyu title is missing",
                            hasText(activity.getWindow().getDecorView(), "NekoAyu")));
        } finally {
            scenario.close();
        }
    }

    @Test
    public void proxyScreenOpens() {
        ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class);
        try {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Button proxyButton = findButton(activity.getWindow().getDecorView(), "Прокси и VPN");
                assertNotNull("Proxy button is missing", proxyButton);
                proxyButton.performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> assertTrue("Proxy screen did not open",
                    hasText(activity.getWindow().getDecorView(), "Системный VPN")));
        } finally {
            scenario.close();
        }
    }

    @Test
    public void tdLibNativeLibraryLoads() throws Exception {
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
