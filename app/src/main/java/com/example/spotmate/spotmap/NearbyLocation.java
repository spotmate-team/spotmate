package com.example.spotmate.spotmap;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationListener;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

final class NearbyLocation {

    interface Result {
        void accept(Location location);
    }

    // 장소 선택 가능 범위: 5km
    static final float LIMIT = 5000f;

    // 위치 권한 확인
    static boolean allowed(Context c) {
        return ContextCompat.checkSelfPermission(
                c, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(
                c, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // 위치 정보의 정확도 및 유효 시간 확인
    static boolean valid(Location l) {
        return l != null
                && l.hasAccuracy()
                && l.getAccuracy() <= 1000
                && android.os.SystemClock.elapsedRealtimeNanos()
                - l.getElapsedRealtimeNanos() >= 0
                && android.os.SystemClock.elapsedRealtimeNanos()
                - l.getElapsedRealtimeNanos() < 120000000000L;
    }

    // 선택한 장소가 현재 위치에서 5km 이내인지 확인
    static boolean within(Location l, double lat, double lng) {
        if (!valid(l)) return false;

        float[] d = new float[1];

        Location.distanceBetween(
                l.getLatitude(),
                l.getLongitude(),
                lat,
                lng,
                d
        );

        return d[0] + l.getAccuracy() <= LIMIT;
    }

    // 현재 위치 가져오기
    static void get(Context c, Result result) {

        // 위치 권한을 직접 확인
        if (ContextCompat.checkSelfPermission(
                c, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(
                c, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {

            result.accept(null);
            return;
        }

        LocationManager lm = (LocationManager)
                c.getSystemService(Context.LOCATION_SERVICE);

        if (lm == null) {
            result.accept(null);
            return;
        }

        Handler h = new Handler(Looper.getMainLooper());

        class Request implements LocationListener {

            boolean done;

            void finish(Location l) {
                if (done) return;

                done = true;

                try {
                    lm.removeUpdates(this);
                } catch (Exception ignored) {
                }

                result.accept(l);
            }

            @Override
            public void onLocationChanged(@NonNull Location l) {
                if (valid(l)) {
                    finish(l);
                }
            }

            @Override
            public void onProviderEnabled(@NonNull String p) {
            }

            @Override
            public void onProviderDisabled(@NonNull String p) {
            }

            @Override
            public void onStatusChanged(
                    String p, int s, Bundle b) {
            }
        }

        Request req = new Request();

        // 최근 위치 정보가 유효하면 바로 사용
        for (String provider : lm.getProviders(true)) {
            try {
                Location l = lm.getLastKnownLocation(provider);

                if (valid(l)) {
                    req.finish(l);
                    return;
                }

            } catch (SecurityException | IllegalArgumentException ignored) {
            }
        }

        // 최근 위치 정보가 없다면 새 위치 요청
        for (String provider : lm.getProviders(true)) {
            try {
                lm.requestLocationUpdates(
                        provider,
                        0,
                        0,
                        req,
                        Looper.getMainLooper()
                );

            } catch (SecurityException | IllegalArgumentException ignored) {
            }
        }

        // 15초 동안 위치를 가져오지 못하면 실패 처리
        h.postDelayed(() -> req.finish(null), 15000);
    }
}