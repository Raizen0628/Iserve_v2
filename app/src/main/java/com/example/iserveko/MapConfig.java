package com.example.iserveko;

import android.content.Context;
import android.preference.PreferenceManager;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;

import java.io.File;

public final class MapConfig {

    private MapConfig() {}

    public static void configureMap(Context context, MapView mapView) {
        Context appContext = context.getApplicationContext();
        try {
            Configuration.getInstance().load(appContext, PreferenceManager.getDefaultSharedPreferences(appContext));
            Configuration.getInstance().setUserAgentValue(appContext.getPackageName());
            File cacheDir = new File(appContext.getCacheDir(), "osmdroid_tiles");
            Configuration.getInstance().setOsmdroidBasePath(cacheDir);
            Configuration.getInstance().setOsmdroidTileCache(cacheDir);
        } catch (Exception ignored) {}

        if (mapView != null) {
            mapView.setTileSource(createMapTilerSource());
            mapView.setMultiTouchControls(true);
        }
    }

    public static ITileSource createMapTilerSource() {
        final String key = BuildConfig.MAPTILER_KEY;
        return new OnlineTileSourceBase(
                "MapTilerStreets", 0, 20, 256, ".png",
                new String[]{"https://api.maptiler.com/maps/streets-v2/256/"}) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                        + MapTileIndex.getZoom(pMapTileIndex) + "/"
                        + MapTileIndex.getX(pMapTileIndex) + "/"
                        + MapTileIndex.getY(pMapTileIndex)
                        + mImageFilenameEnding + "?key=" + key;
            }
        };
    }
}
