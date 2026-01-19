package com.atakmap.android.cotinjector.plugin;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.atakmap.android.cot.CotMapComponent;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.Polyline;
import com.atakmap.coremap.cot.event.CotDetail;
import com.atakmap.coremap.cot.event.CotEvent;
import com.atakmap.coremap.cot.event.CotPoint;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.coremap.maps.time.CoordinatedTime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * GPS Simulation Controller with Circle, Line, and Square patterns
 * Includes path tracing visualization with configurable sizes
 */
public class GpsSimController {

    private static final String TAG = "GpsSimController";

    public enum PathMode {
        LINE,    // Moves in a straight line (eastward)
        CIRCLE,  // Moves in a circle around start point
        SQUARE   // Moves in a square pattern
    }

    /**
     * Callback interface for position updates
     */
    public interface PositionListener {
        void onPositionUpdate(double lat, double lon, double speed, double course);
        void onStatusChange(boolean running, String message);
    }

    // Executor for background simulation
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> task;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Configuration
    private String callsign = "SIM-1";
    private String uid;
    private long intervalMs = 1000;
    private double speedMps = 5.0;
    private PathMode mode = PathMode.CIRCLE;

    // Position state
    private double lat;
    private double lon;
    private double startLat;
    private double startLon;
    private double alt = 10.0;
    private double headingDeg = 0.0;

    // Circle pattern - NOW CONFIGURABLE
    private double theta = 0.0;
    private double radiusM = 100.0;  // Default 100 meters, can be changed

    // Square pattern - NOW CONFIGURABLE
    private int squareSide = 0; // 0=North, 1=East, 2=South, 3=West
    private double squareProgress = 0.0;
    private double squareSideLength = 200.0; // Default 200 meters per side, can be changed

    // Path tracing
    private Polyline pathTrace;
    private List<GeoPoint> pathPoints = new ArrayList<>();
    private MapView mapView;
    private int pathColor = 0xFF00FF00; // Green for default

    // Listener
    private PositionListener listener;

    // Store all traces for history
    private List<Polyline> allTraces = new ArrayList<>();
    private Map<String, Integer> modeColors = new HashMap<>();

    public GpsSimController() {
        this.uid = "SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // Default start position (College Park, MD area)
        this.lat = 38.9897;
        this.lon = -76.9378;
        this.startLat = lat;
        this.startLon = lon;

        // Initialize mode colors
        modeColors.put("LINE", 0xFF0000FF);    // Blue
        modeColors.put("CIRCLE", 0xFF00FF00);  // Green
        modeColors.put("SQUARE", 0xFFFF0000);  // Red
    }

    public void setMapView(MapView mapView) {
        this.mapView = mapView;
    }

    public void setPositionListener(PositionListener listener) {
        this.listener = listener;
    }

    public void setStartPosition(double lat, double lon) {
        this.startLat = lat;
        this.startLon = lon;
        this.lat = lat;
        this.lon = lon;
        Log.d(TAG, "Start position set to: " + lat + ", " + lon);
    }

    /**
     * Set the radius for circle pattern (in meters)
     * @param radiusM radius in meters (min 10, max 10000)
     */
    public void setCircleRadius(double radiusM) {
        this.radiusM = Math.max(10.0, Math.min(10000.0, radiusM));
        Log.d(TAG, "Circle radius set to: " + this.radiusM + " meters");
    }

    /**
     * Get current circle radius
     */
    public double getCircleRadius() {
        return radiusM;
    }

    /**
     * Set the side length for square pattern (in meters)
     * @param sideLength side length in meters (min 10, max 10000)
     */
    public void setSquareSideLength(double sideLength) {
        this.squareSideLength = Math.max(10.0, Math.min(10000.0, sideLength));
        Log.d(TAG, "Square side length set to: " + this.squareSideLength + " meters");
    }

    /**
     * Get current square side length
     */
    public double getSquareSideLength() {
        return squareSideLength;
    }

    public synchronized void configure(String callsign, long intervalMs, double speedMps, PathMode mode) {
        if (callsign != null && !callsign.trim().isEmpty()) {
            this.callsign = callsign.trim();
        }
        this.intervalMs = Math.max(200, intervalMs);
        this.speedMps = Math.max(0.5, Math.min(50.0, speedMps));
        this.mode = mode != null ? mode : PathMode.CIRCLE;

        // Set path color based on mode
        switch (this.mode) {
            case CIRCLE:
                pathColor = 0xFF00FF00; // Green
                break;
            case SQUARE:
                pathColor = 0xFFFF0000; // Red
                break;
            case LINE:
                pathColor = 0xFF0000FF; // Blue
                break;
        }

        Log.d(TAG, "Configured: callsign=" + this.callsign + ", interval=" + this.intervalMs +
                "ms, speed=" + this.speedMps + "m/s, mode=" + this.mode +
                ", radius=" + this.radiusM + "m, squareSide=" + this.squareSideLength + "m");
    }

    public synchronized boolean isRunning() {
        return task != null && !task.isCancelled() && !task.isDone();
    }

    public String getCallsign() {
        return callsign;
    }

    public String getUid() {
        return uid;
    }

    public synchronized void start() {
        if (isRunning()) {
            Log.w(TAG, "Already running");
            return;
        }

        // Reset position to start
        lat = startLat;
        lon = startLon;
        theta = 0.0;
        squareSide = 0;
        squareProgress = 0.0;

        // Clear and initialize path trace
        pathPoints.clear();
        pathPoints.add(new GeoPoint(lat, lon));
        createPathTrace();

        Log.d(TAG, "Starting simulation: " + callsign + " at (" + lat + ", " + lon + ") mode=" + mode +
                " radius=" + radiusM + "m squareSide=" + squareSideLength + "m");

        task = executor.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                try {
                    tick();
                } catch (Exception e) {
                    Log.e(TAG, "Tick error", e);
                }
            }
        }, 0, intervalMs, TimeUnit.MILLISECONDS);

        notifyStatus(true, "Running: " + mode.name() + " pattern");
    }

    public synchronized void stop() {
        if (task != null) {
            task.cancel(false);
            task = null;
            Log.d(TAG, "Simulation stopped");
            notifyStatus(false, "Stopped");

            // Store the trace instead of removing it (keeps history)
            if (pathTrace != null) {
                allTraces.add(pathTrace);
                pathTrace = null;
            }
            pathPoints.clear();
        }
    }

    /**
     * Clear all traces from the map (current and historical)
     */
    public void clearAllTraces() {
        if (mapView == null) return;

        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    // Remove current trace if exists
                    if (pathTrace != null) {
                        mapView.getRootGroup().removeItem(pathTrace);
                        pathTrace = null;
                    }

                    // Remove all historical traces
                    for (Polyline trace : allTraces) {
                        if (trace != null) {
                            mapView.getRootGroup().removeItem(trace);
                        }
                    }
                    allTraces.clear();
                    pathPoints.clear();

                    Log.d(TAG, "All traces cleared");
                } catch (Exception e) {
                    Log.e(TAG, "Error clearing traces", e);
                }
            }
        });
    }

    public void shutdown() {
        stop();
        clearAllTraces();
        executor.shutdownNow();
    }

    private void tick() {
        // Calculate time delta
        double dt = intervalMs / 1000.0;
        double distanceM = speedMps * dt;

        switch (mode) {
            case LINE:
                updateLinePath(distanceM);
                break;
            case CIRCLE:
                updateCirclePath(dt);
                break;
            case SQUARE:
                updateSquarePath(distanceM);
                break;
        }

        // Add point to path trace
        GeoPoint currentPoint = new GeoPoint(lat, lon);
        pathPoints.add(currentPoint);
        updatePathTrace();

        // Dispatch CoT event
        dispatchCotEvent();

        // Notify listener on main thread
        if (listener != null) {
            final double fLat = lat, fLon = lon, fSpeed = speedMps, fCourse = headingDeg;
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    listener.onPositionUpdate(fLat, fLon, fSpeed, fCourse);
                }
            });
        }
    }

    private void updateLinePath(double distanceM) {
        // Move eastward
        headingDeg = 90.0;
        lon += metersToLonDegrees(distanceM, lat);
    }

    private void updateCirclePath(double dt) {
        // Angular velocity = linear velocity / radius
        double angularVelocity = speedMps / radiusM;
        theta += angularVelocity * dt;

        // Calculate new position
        double dNorth = radiusM * Math.sin(theta);
        double dEast = radiusM * Math.cos(theta);

        lat = startLat + metersToLatDegrees(dNorth);
        lon = startLon + metersToLonDegrees(dEast, startLat);

        // Heading is tangent to circle (perpendicular to radius)
        headingDeg = (Math.toDegrees(theta) + 90.0) % 360.0;
        if (headingDeg < 0) headingDeg += 360.0;
    }

    private void updateSquarePath(double distanceM) {
        squareProgress += distanceM;

        // Check if we've completed current side
        if (squareProgress >= squareSideLength) {
            squareProgress = 0;
            squareSide = (squareSide + 1) % 4;
        }

        // Calculate position based on current side
        double offsetLat = 0;
        double offsetLon = 0;

        switch (squareSide) {
            case 0: // North
                headingDeg = 0.0;
                offsetLat = metersToLatDegrees(squareProgress);
                offsetLon = 0;
                break;
            case 1: // East
                headingDeg = 90.0;
                offsetLat = metersToLatDegrees(squareSideLength);
                offsetLon = metersToLonDegrees(squareProgress, startLat);
                break;
            case 2: // South
                headingDeg = 180.0;
                offsetLat = metersToLatDegrees(squareSideLength - squareProgress);
                offsetLon = metersToLonDegrees(squareSideLength, startLat);
                break;
            case 3: // West
                headingDeg = 270.0;
                offsetLat = 0;
                offsetLon = metersToLonDegrees(squareSideLength - squareProgress, startLat);
                break;
        }

        lat = startLat + offsetLat;
        lon = startLon + offsetLon;
    }

    private void createPathTrace() {
        if (mapView == null) return;

        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    pathTrace = new Polyline(uid + "-trace-" + System.currentTimeMillis());
                    pathTrace.setStrokeColor(pathColor);
                    pathTrace.setStrokeWeight(3.0);

                    GeoPoint[] points = pathPoints.toArray(new GeoPoint[0]);
                    pathTrace.setPoints(points);

                    mapView.getRootGroup().addItem(pathTrace);
                    Log.d(TAG, "Path trace created with color: " + String.format("0x%08X", pathColor));
                } catch (Exception e) {
                    Log.e(TAG, "Error creating path trace", e);
                }
            }
        });
    }

    private void updatePathTrace() {
        if (mapView == null || pathTrace == null) return;

        // Limit path points to last 500 to avoid memory issues
        if (pathPoints.size() > 500) {
            pathPoints.remove(0);
        }

        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (pathTrace != null) {
                        GeoPoint[] points = pathPoints.toArray(new GeoPoint[0]);
                        pathTrace.setPoints(points);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error updating path trace", e);
                }
            }
        });
    }

    private void dispatchCotEvent() {
        try {
            CotEvent event = new CotEvent();

            event.setUID(uid);
            event.setType("a-f-G-U-C");  // Friendly Ground Unit Combat
            event.setHow("m-g");          // Machine GPS
            event.setVersion("2.0");

            // Timing
            CoordinatedTime now = new CoordinatedTime();
            event.setTime(now);
            event.setStart(now);
            event.setStale(new CoordinatedTime(now.getMilliseconds() + 30000)); // 30 sec stale

            // Position
            CotPoint point = new CotPoint(lat, lon, alt, 10.0, 10.0);
            event.setPoint(point);

            // Detail
            CotDetail detail = new CotDetail("detail");

            CotDetail contact = new CotDetail("contact");
            contact.setAttribute("callsign", callsign);
            detail.addChild(contact);

            CotDetail track = new CotDetail("track");
            track.setAttribute("speed", String.format("%.2f", speedMps));
            track.setAttribute("course", String.format("%.1f", headingDeg));
            detail.addChild(track);

            CotDetail remarks = new CotDetail("remarks");
            remarks.setInnerText("Simulated " + mode.name() + " pattern");
            detail.addChild(remarks);

            event.setDetail(detail);

            // Dispatch using ATAK's internal dispatcher
            CotMapComponent.getInternalDispatcher().dispatch(event);

            Log.v(TAG, String.format("CoT: %s @ (%.6f, %.6f) hdg=%.1f mode=%s",
                    callsign, lat, lon, headingDeg, mode));

        } catch (Exception e) {
            Log.e(TAG, "Error dispatching CoT", e);
        }
    }

    private void notifyStatus(final boolean running, final String message) {
        if (listener != null) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    listener.onStatusChange(running, message);
                }
            });
        }
    }

    // Conversion utilities
    private static double metersToLatDegrees(double meters) {
        return meters / 111320.0;
    }

    private static double metersToLonDegrees(double meters, double atLatDeg) {
        double latRad = Math.toRadians(atLatDeg);
        double metersPerDeg = 111320.0 * Math.cos(latRad);
        if (metersPerDeg < 1e-6) metersPerDeg = 1e-6;
        return meters / metersPerDeg;
    }
}