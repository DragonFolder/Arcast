package dev.arcast;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns a typed place name ("Quezon City", "Cebu, Philippines") into coordinates.
 * Tries the phone's built-in Geocoder first, then falls back to OpenStreetMap (Nominatim).
 * Blocking: call from a background thread.
 */
public final class Geo {
    private Geo() {}

    public static final class Place {
        public final String label;
        public final double lat, lon;
        public final String countryCode;   // ISO 3166 two letters, or null
        Place(String label, double lat, double lon, String countryCode) {
            this.label = label; this.lat = lat; this.lon = lon; this.countryCode = countryCode;
        }
    }

    public static List<Place> search(Context c, String query) throws IOException {
        List<Place> out = new ArrayList<>();
        if (Geocoder.isPresent()) {
            try {
                @SuppressWarnings("deprecation")
                List<Address> list = new Geocoder(c, Locale.getDefault()).getFromLocationName(query, 5);
                if (list != null) {
                    for (Address a : list) {
                        if (a.hasLatitude() && a.hasLongitude()) {
                            out.add(new Place(label(a), a.getLatitude(), a.getLongitude(), a.getCountryCode()));
                        }
                    }
                }
            } catch (Exception ignored) {
                // fall through to OpenStreetMap
            }
        }
        if (out.isEmpty()) out.addAll(nominatim(query));
        return out;
    }

    private static String label(Address a) {
        if (a.getMaxAddressLineIndex() >= 0 && a.getAddressLine(0) != null) return a.getAddressLine(0);
        StringBuilder b = new StringBuilder();
        for (String part : new String[]{a.getLocality(), a.getAdminArea(), a.getCountryName()}) {
            if (part == null || part.isEmpty()) continue;
            if (b.length() > 0) b.append(", ");
            b.append(part);
        }
        return b.length() > 0 ? b.toString() : "Unnamed place";
    }

    private static List<Place> nominatim(String query) throws IOException {
        List<Place> out = new ArrayList<>();
        URL url = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=5&q="
                + URLEncoder.encode(query, "UTF-8"));
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("User-Agent", "Arcast/1.0 (personal Android app)");
        conn.setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag());
        try {
            if (conn.getResponseCode() != 200) throw new IOException("Place search failed (" + conn.getResponseCode() + ")");
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                JSONObject addr = o.optJSONObject("address");
                String cc = addr != null ? addr.optString("country_code", null) : null;
                out.add(new Place(o.optString("display_name", query),
                        Double.parseDouble(o.getString("lat")),
                        Double.parseDouble(o.getString("lon")), cc));
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Couldn't read place search results", e);
        } finally {
            conn.disconnect();
        }
        return out;
    }

    // ---------- time zone of a place ----------

    /**
     * The IANA time zone at a place (e.g. "Asia/Manila"), which also covers its past daylight-saving
     * rules. Asks Open-Meteo (free, no key); if that fails and the country has only one time zone,
     * uses that. Returns null when it can't tell. Blocking: call from a background thread.
     */
    public static String timeZone(Place p) {
        try {
            URL url = new URL(String.format(Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&timezone=auto&forecast_days=1",
                    p.lat, p.lon));
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            try {
                if (conn.getResponseCode() == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) sb.append(line);
                    }
                    String tz = new JSONObject(sb.toString()).optString("timezone", "");
                    if (isZone(tz)) return tz;
                }
            } finally {
                conn.disconnect();
            }
        } catch (Exception ignored) {
            // fall back to the country
        }
        String[] zones = zonesOf(p.countryCode);
        return zones.length == 1 ? zones[0] : null;
    }

    /** Time zones used in a country, for a picker when the country has several. */
    public static String[] zonesOf(String countryCode) {
        if (countryCode == null || countryCode.isEmpty()) return new String[0];
        try {
            java.util.Set<String> ids = android.icu.util.TimeZone.getAvailableIDs(
                    android.icu.util.TimeZone.SystemTimeZoneType.CANONICAL_LOCATION,
                    countryCode.toUpperCase(Locale.US), null);
            return ids.toArray(new String[0]);
        } catch (Exception e) {
            return new String[0];
        }
    }

    public static boolean isZone(String id) {
        if (id == null || id.isEmpty()) return false;
        try {
            java.time.ZoneId.of(id);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
