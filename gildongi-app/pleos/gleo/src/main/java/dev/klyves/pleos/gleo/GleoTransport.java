package dev.klyves.pleos.gleo;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Gleo Intent and Callback transport, independent of an app's actions and state. */
public final class GleoTransport {
    public static final String ACTION_PARAM = "ACTION_PARAM";
    public static final String RESPONSE_ACTION =
            "ai.pleos.playground.intent.action.APP_ACTION_RESPONSE";
    public static final String GLEO_PACKAGE = "ai.umos.ambientai";
    public static final int MAX_PAYLOAD_CHARS = 4096;

    private GleoTransport() {}

    /** Accepts the guide's bare action and the package-prefixed form seen on Gleo. */
    public static String normalizeAction(
            String action, String packageName, Collection<String> functionNames) {
        if (action == null) return null;
        if (functionNames.contains(action)) return action;
        String prefix = packageName + ".";
        if (action.startsWith(prefix)) {
            String bare = action.substring(prefix.length());
            if (functionNames.contains(bare)) return bare;
        }
        return null;
    }

    /**
     * Reads JSON, double-encoded JSON, or individual extras, keeping only declared keys.
     * The app remains responsible for required fields, accepted types, and domain limits.
     */
    @SuppressWarnings("deprecation")
    public static Map<String, Object> readParameters(
            Intent intent, Collection<String> allowedKeys) throws JSONException {
        Bundle extras = intent.getExtras();
        JSONObject payload;
        if (extras != null && extras.containsKey(ACTION_PARAM)) {
            Object raw = extras.get(ACTION_PARAM);
            if (raw == null) {
                payload = new JSONObject();
            } else if (raw instanceof String) {
                String encoded = (String) raw;
                if (encoded.length() > MAX_PAYLOAD_CHARS) {
                    throw new IllegalArgumentException("The parameter payload is too large.");
                }
                Object decoded = parseValue(isBlank(encoded) ? "{}" : encoded);
                if (decoded instanceof String) decoded = parseValue((String) decoded);
                if (decoded instanceof JSONObject) {
                    payload = (JSONObject) decoded;
                } else if (decoded == JSONObject.NULL) {
                    payload = new JSONObject();
                } else {
                    throw new IllegalArgumentException("Action parameters must be a JSON object.");
                }
            } else {
                throw new IllegalArgumentException("ACTION_PARAM must contain a JSON string.");
            }
        } else {
            payload = new JSONObject();
            if (extras != null) {
                for (String key : allowedKeys) {
                    if (extras.containsKey(key)) payload.put(key, extras.get(key));
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (String key : allowedKeys) {
            if (payload.has(key)) {
                Object value = payload.opt(key);
                result.put(key, value == JSONObject.NULL ? null : value);
            }
        }
        return result;
    }

    private static Object parseValue(String text) throws JSONException {
        JSONTokener parser = new JSONTokener(text);
        Object value = parser.nextValue();
        if (parser.nextClean() != '\u0000') {
            throw new IllegalArgumentException("Unexpected data after the parameter object.");
        }
        return value;
    }

    private static boolean isBlank(String text) {
        for (int index = 0; index < text.length(); index++) {
            char value = text.charAt(index);
            if (!Character.isWhitespace(value) && !Character.isSpaceChar(value)) return false;
        }
        return true;
    }

    /** The protocol's data field is a JSON array encoded as a string. */
    public static JSONObject createCallback(
            String functionName,
            String status,
            String message,
            String mode,
            List<? extends Map<String, ?>> data) throws JSONException {
        JSONArray items = new JSONArray();
        for (Map<String, ?> item : data) items.put(new JSONObject(item));
        return new JSONObject()
                .put("functionName", functionName)
                .put("status", status)
                .put("message", message)
                .put("mode", mode)
                .put("data", items.toString());
    }

    /** Dispatch means sendBroadcast returned; it does not prove Gleo accepted the response. */
    public static void sendCallback(Context context, JSONObject response) {
        context.sendBroadcast(new Intent(RESPONSE_ACTION)
                .putExtra("packageName", context.getPackageName())
                .putExtra("response", response.toString()));
    }
}
