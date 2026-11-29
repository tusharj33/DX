package com.tj.risk.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Reads config.properties once (static block) and lets any key be overridden
 * with a -D system property, so Jenkins can switch browser or environment without code changes.
 */
public final class ConfigReader {

    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = ConfigReader.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in == null) throw new IllegalStateException("config.properties not found on classpath");
            PROPS.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load config.properties", e);
        }
    }

    private ConfigReader() { }   // utility class: no objects

    public static String get(String key) {
        String value = System.getProperty(key, PROPS.getProperty(key));
        if (value == null) throw new IllegalArgumentException("Missing config key: " + key);
        return value.trim();
    }

    public static int getInt(String key) { return Integer.parseInt(get(key)); }

    public static boolean getBoolean(String key) { return Boolean.parseBoolean(get(key)); }
}
