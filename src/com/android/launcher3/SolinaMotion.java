/*
 * Copyright 2026, Solina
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

package com.android.launcher3;

import android.content.Context;

import app.lawnchair.preferences.PreferenceManager;

/**
 * Solina motion: app-open animation styles and the global animation speed switch.
 *
 * <p>The styles and the speed switch are behaviors inspired by Supernova's motion
 * system, re-implemented from scratch on top of the stock Launcher3 launch paths
 * (no Supernova code is used here). The master switch {@code pref_solimaMotion}
 * gates everything: when it is off, the style falls back to {@link #APP_OPEN_SYSTEM}
 * and the duration scale is 1.0, i.e. stock Launcher3 behavior.
 *
 * <p>Every duration scaled by the speed switch goes through
 * {@link #scaleDuration(Context, long)} so the factor lives in exactly one place.
 */
public final class SolinaMotion {

    // App-open animation styles (pref_appOpenAnimationStyle).
    public static final String APP_OPEN_SYSTEM = "system";
    public static final String APP_OPEN_CIRCLE = "circle";
    public static final String APP_OPEN_ADAPTIVE_ICON = "adaptive_icon";
    public static final String APP_OPEN_REVEAL = "reveal";
    public static final String APP_OPEN_SLIDE_UP = "slide_up";
    public static final String APP_OPEN_ZOOM = "zoom";
    public static final String APP_OPEN_BLINK = "blink";
    public static final String APP_OPEN_SLIDE_LEFT = "slide_left";

    // Global animation speed (pref_solinaAnimationSpeed).
    public static final String SPEED_RELAXED = "relaxed";
    public static final String SPEED_FAST = "fast";

    /**
     * Fast plays every Solina-scaled animation at 60% of its relaxed duration.
     * Relaxed is 1.0x, i.e. the current stock timing (no regression by default).
     */
    public static final float FAST_DURATION_SCALE = 0.6f;

    private SolinaMotion() {
    }

    /** Master motion switch ({@code pref_solimaMotion}, default on). */
    public static boolean isMotionEnabled(Context context) {
        try {
            return PreferenceManager.getInstance(context).getSolimaMotion().get();
        } catch (Exception e) {
            // Preferences not ready (early init, tests): behave as if motion is on so the
            // stock animation path is used instead of crashing the launch.
            return true;
        }
    }

    /** The selected app-open style, or {@link #APP_OPEN_SYSTEM} when motion is off. */
    public static String getAppOpenStyle(Context context) {
        if (!isMotionEnabled(context)) {
            return APP_OPEN_SYSTEM;
        }
        try {
            String style = PreferenceManager.getInstance(context)
                    .getAppOpenAnimationStyle().get();
            return isKnownStyle(style) ? style : APP_OPEN_SYSTEM;
        } catch (Exception e) {
            return APP_OPEN_SYSTEM;
        }
    }

    /**
     * Central duration-scale factor: 1.0 for Relaxed, {@link #FAST_DURATION_SCALE} for Fast.
     * Motion off also means 1.0 (stock timing).
     */
    public static float getDurationScale(Context context) {
        if (!isMotionEnabled(context)) {
            return 1f;
        }
        try {
            return SPEED_FAST.equals(
                    PreferenceManager.getInstance(context).getSolinaAnimationSpeed().get())
                    ? FAST_DURATION_SCALE : 1f;
        } catch (Exception e) {
            return 1f;
        }
    }

    /** Scales a duration in milliseconds by the global speed factor (never below 1ms). */
    public static long scaleDuration(Context context, long durationMs) {
        return Math.max(1L, Math.round(durationMs * getDurationScale(context)));
    }

    /** Scales a duration in milliseconds by the global speed factor (never below 1ms). */
    public static int scaleDuration(Context context, int durationMs) {
        return (int) scaleDuration(context, (long) durationMs);
    }

    private static boolean isKnownStyle(String style) {
        return APP_OPEN_SYSTEM.equals(style)
                || APP_OPEN_CIRCLE.equals(style)
                || APP_OPEN_ADAPTIVE_ICON.equals(style)
                || APP_OPEN_REVEAL.equals(style)
                || APP_OPEN_SLIDE_UP.equals(style)
                || APP_OPEN_ZOOM.equals(style)
                || APP_OPEN_BLINK.equals(style)
                || APP_OPEN_SLIDE_LEFT.equals(style);
    }
}
