package com.kakao.maps.open.android.route;

import com.kakao.maps.open.android.Route;
import com.kakao.maps.open.android.ThreadTask;
import com.kakao.vectormap.CoordConverter;
import com.kakao.vectormap.LatLng;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RouteParseTask extends ThreadTask<RouteParseTask.OnPointsParseCallback, List<List<LatLng>>> {

    public interface OnPointsParseCallback {
        void onPointsParsed(List<List<LatLng>> result);
    }

    private OnPointsParseCallback callback;

    @Override
    protected List<List<LatLng>> doInBackground(OnPointsParseCallback callback) {
        this.callback = callback;

        List<List<LatLng>> result = new ArrayList<>();

        String[] ptsArray = new String[] {
                Route.PTS_1, Route.PTS_2, Route.PTS_3, Route.PTS_4, Route.PTS_5, Route.PTS_6,
                Route.PTS_7, Route.PTS_8, Route.PTS_9, Route.PTS_10, Route.PTS_11, Route.PTS_12,
                Route.PTS_13, Route.PTS_14, Route.PTS_15, Route.PTS_16, Route.PTS_17,
                Route.PTS_18, Route.PTS_19, Route.PTS_20 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_21, Route.PTS_22 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_23 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_24, Route.PTS_25 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_26, Route.PTS_27, Route.PTS_28 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_29 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_30, Route.PTS_31, Route.PTS_32, Route.PTS_33,
                Route.PTS_34 };
        result.add(parsePoints(ptsArray));

        ptsArray = new String[] { Route.PTS_35, Route.PTS_36, Route.PTS_37 };
        result.add(parsePoints(ptsArray));

        return result;
    }

    private List<LatLng> parsePoints(String[] ptsArray) {
        List<LatLng> result = new ArrayList<>();
        ArrayList<String> strPoints = new ArrayList<>();

        for (String pts : ptsArray) {
            Collections.addAll(strPoints, pts.split("\\|"));
        }

        for (int i = 0; i < strPoints.size(); i++) {
            String[] xys = strPoints.get(i).split(",");
            if (xys.length == 2) {
                LatLng latLng = CoordConverter.toLatLngFromWCONG(
                        Integer.valueOf(xys[0]), Integer.valueOf(xys[1]));
                result.add(latLng);
            }
        }
        return result;
    }

    @Override
    protected void onPostExecute(List<List<LatLng>> result) {
        if (callback != null) {
            callback.onPointsParsed(result);
        }
    }
}
