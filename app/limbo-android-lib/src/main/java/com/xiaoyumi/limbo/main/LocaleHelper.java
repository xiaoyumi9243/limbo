package com.xiaoyumi.limbo.main;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * App language selection (Follow system / Chinese / English).
 *
 * The UI only ships Chinese and English, so "follow system" resolves to Chinese
 * when the device language is any Chinese variant and to English for everything
 * else. Every Activity and the Application wrap their base context, so both the
 * Compose screens and the remaining platform dialogs read the same language.
 */
public final class LocaleHelper {

    public static final String LANG_SYSTEM = "system";
    public static final String LANG_ZH = "zh";
    public static final String LANG_EN = "en";

    private LocaleHelper() {
    }

    /** Language actually used by the UI: the stored choice, or the system one. */
    public static String effectiveLanguage(Context context) {
        String stored = LimboSettingsManager.getLanguage(context);
        if (LANG_ZH.equals(stored) || LANG_EN.equals(stored))
            return stored;
        return "zh".equals(systemLanguage(context)) ? LANG_ZH : LANG_EN;
    }

    /** Device language, never the one we may have overridden through Locale.setDefault(). */
    public static String systemLanguage(Context context) {
        try {
            LocaleList locales = context.getResources().getConfiguration().getLocales();
            if (locales != null && locales.size() > 0)
                return locales.get(0).getLanguage();
        } catch (Throwable ignored) {
        }
        return Locale.getDefault().getLanguage();
    }

    public static Locale localeOf(String language) {
        return LANG_ZH.equals(language) ? Locale.SIMPLIFIED_CHINESE : Locale.ENGLISH;
    }

    /** Context whose resources resolve strings in the selected language. */
    public static Context wrap(Context base) {
        String language = effectiveLanguage(base);
        Locale locale = localeOf(language);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            configuration.setLocales(new LocaleList(locale));
        return base.createConfigurationContext(configuration);
    }
}
