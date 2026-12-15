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
        Place(String label, double lat, double lon) { this.label = label; this.lat = lat; this.lon = lon; }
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
                            out.add(new Place(label(a), a.getLatitude(), a.getLongitude()));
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
        URL url = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&q="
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
                out.add(new Place(o.optString("display_name", query),
                        Double.parseDouble(o.getString("lat")),
                        Double.parseDouble(o.getString("lon"))));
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
}
