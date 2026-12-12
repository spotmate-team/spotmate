package com.example.spotmate;
import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationListener;
import android.os.Handler;
import android.os.Looper;
import androidx.core.content.ContextCompat;

// 위치는 기기에서만 사용하며 오래되거나 부정확한 위치는 등록에 사용하지 않음
final class NearbyLocation {
    interface Result { void accept(Location location); }
    static final float LIMIT = 5000f;
    static boolean allowed(Context c) { return ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED; }
    static boolean valid(Location l) { return l != null && l.hasAccuracy() && l.getAccuracy() <= 1000 && android.os.SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos() >= 0 && android.os.SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos() < 120000000000L; }
    static boolean within(Location l,double lat,double lng) { if(!valid(l)) return false; float[] d=new float[1]; Location.distanceBetween(l.getLatitude(),l.getLongitude(),lat,lng,d); return d[0]+l.getAccuracy()<=LIMIT; }
    static void get(Context c, Result result) {
        if(!allowed(c)){result.accept(null);return;}
        LocationManager lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
        Handler h=new Handler(Looper.getMainLooper());
        class Request implements LocationListener {
            boolean done;
            void finish(Location l){if(done)return;done=true;try{lm.removeUpdates(this);}catch(Exception ignored){} result.accept(l);}
            public void onLocationChanged(Location l){if(valid(l))finish(l);}
            public void onProviderEnabled(String p){} public void onProviderDisabled(String p){} public void onStatusChanged(String p,int s,android.os.Bundle b){}
        }
        Request req=new Request();
        try { for(String provider:lm.getProviders(true)){Location l=lm.getLastKnownLocation(provider);if(valid(l)){req.finish(l);return;}} }catch(Exception ignored){}
        for(String provider:lm.getProviders(true)){try{lm.requestLocationUpdates(provider,0,0,req,Looper.getMainLooper());}catch(Exception ignored){}}
        h.postDelayed(()->req.finish(null),15000);
    }
}
