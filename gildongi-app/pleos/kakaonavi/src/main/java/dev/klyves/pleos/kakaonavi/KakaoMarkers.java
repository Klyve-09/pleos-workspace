package dev.klyves.pleos.kakaonavi;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import com.kakaomobility.knsdk.KNSDK;
import com.kakaomobility.knsdk.common.util.DoublePoint;
import com.kakaomobility.knsdk.common.util.FloatPoint;
import com.kakaomobility.knsdk.map.knmapview.KNMapView;
import com.kakaomobility.knsdk.map.knmapview.idl.KNMarkerEventListener;
import com.kakaomobility.knsdk.map.uicustomsupport.renewal.KNMapMarker;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Only manages the host's markers, leaving SDK route and location overlays alone. */
final class KakaoMarkers implements KNMarkerEventListener {
    private static final int SELECTED_COLOR = 0xff124cb4;
    private static final class Rendered {
        final MapMarker value;
        final KNMapMarker marker;
        final Bitmap regular, selected;

        Rendered(MapMarker value, KNMapMarker marker, Bitmap regular, Bitmap selected) {
            this.value = value;
            this.marker = marker;
            this.regular = regular;
            this.selected = selected;
        }
    }

    private final Handler main;
    private final KakaoNavigator.MarkerListener listener;
    private final Map<String, Rendered> rendered = new LinkedHashMap<>();
    private KNMapView view;
    private KNMarkerEventListener previous;
    private int generation;
    private boolean interactive;

    KakaoMarkers(Handler main, KakaoNavigator.MarkerListener listener) {
        this.main = main;
        this.listener = listener;
    }

    void attach(KNMapView view, int generation) {
        this.view = view;
        this.generation = generation;
        previous = view.getKnMarkerEventListener();
        view.setKnMarkerEventListener(this);
    }

    void detach() {
        if (view == null) return;
        if (view.getKnMarkerEventListener() == this) view.setKnMarkerEventListener(previous);
        rendered.values().forEach(item -> view.removeMarker(item.marker));
        rendered.clear();
        view = null;
        previous = null;
    }

    void update(List<MapMarker> markers, String selectedId, boolean interactive) {
        this.interactive = interactive;
        if (view == null) return;
        Map<String, MapMarker> wanted = new LinkedHashMap<>();
        if (interactive) markers.forEach(marker -> wanted.putIfAbsent(marker.id, marker));
        rendered.values().removeIf(item -> {
            if (item.value.equals(wanted.get(item.value.id))) return false;
            view.removeMarker(item.marker);
            return true;
        });
        for (MapMarker value : wanted.values()) {
            boolean selected = value.id.equals(selectedId);
            Rendered item = rendered.get(value.id);
            if (item == null) {
                KNMapMarker marker = new KNMapMarker(project(value.latitude, value.longitude));
                marker.setTag(marker.getId());
                marker.setInfo(value.id);
                marker.setUseSingleTapped(true);
                float density = view.getResources().getDisplayMetrics().density;
                item = new Rendered(value, marker, icon(value.label, density, false),
                        icon(value.label, density, true));
                applyStyle(item, selected);
                view.addMarker(marker);
                rendered.put(value.id, item);
            } else {
                applyStyle(item, selected);
            }
        }
    }

    private static void applyStyle(Rendered item, boolean selected) {
        Bitmap icon = selected ? item.selected : item.regular;
        if (item.marker.getIcon() != icon) {
            item.marker.setIcon(icon);
            item.marker.setPriority(selected ? 10 : 0);
        }
    }

    FloatPoint position(String id) {
        Rendered item = rendered.get(id);
        return item == null ? null : item.marker.getCoordinate();
    }

    static FloatPoint project(double latitude, double longitude) {
        DoublePoint point = KNSDK.INSTANCE.convertWGS84ToKATEC(longitude, latitude);
        return new FloatPoint((float) point.getX(), (float) point.getY());
    }

    private static Bitmap icon(String label, float density, boolean selected) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(12);
        String title = label.codePointCount(0, label.length()) > 12
                ? label.substring(0, label.offsetByCodePoints(0, 12)) + "…" : label;
        float width = (float) Math.ceil(paint.measureText(title)) + 32;
        Bitmap bitmap = Bitmap.createBitmap((int) Math.ceil(width * density),
                (int) Math.ceil(32 * density), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(density, density);
        paint.setColor(selected ? SELECTED_COLOR : 0xff24272c);
        canvas.drawRoundRect(1, 1, width - 1, 27, 12, 12, paint);
        canvas.drawCircle(width / 2, 26, 5, paint);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(selected ? 2 : 1);
        canvas.drawRoundRect(1, 1, width - 1, 27, 12, 12, paint);
        paint.setStyle(Paint.Style.FILL);
        if (selected) {
            paint.setStrokeWidth(2);
            canvas.drawLine(9, 14, 12, 17, paint);
            canvas.drawLine(12, 17, 18, 10, paint);
        } else {
            canvas.drawCircle(13, 14, 3, paint);
        }
        canvas.drawText(title, 23, 18, paint);
        return bitmap;
    }

    @Override public void onSingleTapped(KNMapView source, KNMapMarker marker) {
        main.post(() -> {
            if (source != view) return;
            Rendered item = rendered.get(marker.getInfo());
            if (item != null && item.marker == marker && marker.getTag() == marker.getId()) {
                if (interactive) listener.onMarkerSelected(item.value.id, generation);
            } else if (previous != null && marker.getTag() != marker.getId()) {
                previous.onSingleTapped(source, marker);
            }
        });
    }

    @Override public void onCalloutBubbleSelected(KNMapView source, KNMapMarker marker) {
        if (previous != null) previous.onCalloutBubbleSelected(source, marker);
    }

    @Override public void onDoubleTapped(KNMapView source, KNMapMarker marker) {
        if (previous != null) previous.onDoubleTapped(source, marker);
    }

    @Override public void onLongPressed(KNMapView source, KNMapMarker marker) {
        if (previous != null) previous.onLongPressed(source, marker);
    }

    @Override public void onMarkerAnimateEnded(KNMapView source, KNMapMarker marker) {
        if (previous != null) previous.onMarkerAnimateEnded(source, marker);
    }
}
