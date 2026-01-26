//package com.atakmap.android.gpssimulator.plugin;
//
//import android.graphics.Color;
//import android.os.Handler;
//import android.os.Looper;
//import android.util.Log;
//
//import com.atakmap.android.maps.MapView;
//import com.atakmap.android.maps.Polyline;
//import com.atakmap.coremap.maps.coords.GeoPoint;
//import com.atakmap.coremap.maps.coords.GeoPointMetaData;
//
//import java.util.ArrayList;
//import java.util.List;
//
///**
// * Controller for GPS simulation with different path modes and visual path tracking
// * Optimized with dynamic line length and checkpoint continuation
// */
//public class GpsSimController {
//
//    private static final String TAG = "GpsSimController";
//    private static final int MAX_PATH_POINTS = 1000; // Prevent memory issues
//
//    public enum PathMode {
//        LINE,
//        CIRCLE,
//        SQUARE
//    }
//
//    public interface PositionListener {
//        void onPositionUpdate(GeoPoint position, double heading, double speed);
//        void onSimulationStopped();
//    }
//
//    private PositionListener positionListener;
//    private PathMode currentMode = PathMode.CIRCLE;
//    private GeoPoint centerPoint;
//    private GeoPoint lastKnownPosition; // Track last position for continuation
//    private double radius = 100.0; // meters
//    private double squareSideLength = 200.0; // meters
//    private double lineLength = 500.0; // meters - NOW CONFIGURABLE
//    private double speed = 5.0; // m/s
//    private boolean running = false;
//    private String callsign = "SIM";
//    private long updateInterval = 1000; // ms
//
//    private Handler handler;
//    private Runnable updateRunnable;
//    private MapView mapView;
//
//    // Path visualization - KEEP HISTORY
//    private Polyline currentPathPolyline;
//    private List<GeoPoint> currentPathPoints = new ArrayList<>();
//    private List<Polyline> pathHistory = new ArrayList<>();
//    private int pathColor = Color.GREEN;
//
//    // Simulation state
//    private double currentAngle = 0;
//    private int squareSegment = 0;
//    private double lineDistance = 0;
//    private GeoPoint currentPosition; // Current position during simulation
//
//    public GpsSimController() {
//        handler = new Handler(Looper.getMainLooper());
//        Log.d(TAG, "GpsSimController created");
//    }
//
//    public void setMapView(MapView mapView) {
//        this.mapView = mapView;
//    }
//
//    public void setPositionListener(PositionListener listener) {
//        this.positionListener = listener;
//    }
//
//    public void setMode(PathMode mode) {
//        this.currentMode = mode;
//        resetSimulation();
//        Log.d(TAG, "Mode set to: " + mode);
//    }
//
//    public void setStartPosition(double lat, double lon) {
//        this.centerPoint = new GeoPoint(lat, lon);
//        resetSimulation();
//    }
//
//    public void setCenterPoint(GeoPoint point) {
//        this.centerPoint = point;
//        resetSimulation();
//    }
//
//    public void setRadius(double radius) {
//        this.radius = Math.max(10.0, Math.min(10000.0, radius));
//        Log.d(TAG, "Circle radius set to: " + this.radius + " meters");
//    }
//
//    public void setCircleRadius(double radius) {
//        setRadius(radius);
//    }
//
//    public void setSquareSideLength(double sideLength) {
//        this.squareSideLength = Math.max(10.0, Math.min(10000.0, sideLength));
//        Log.d(TAG, "Square side length set to: " + this.squareSideLength + " meters");
//    }
//
//    /**
//     * Set line length for LINE mode (configurable, not hardcoded)
//     */
//    public void setLineLength(double length) {
//        this.lineLength = Math.max(10.0, Math.min(50000.0, length));
//        Log.d(TAG, "Line length set to: " + this.lineLength + " meters");
//    }
//
//    public void setSpeed(double speed) {
//        this.speed = speed;
//    }
//
//    /**
//     * Get last known position from previous simulation
//     */
//    public GeoPoint getLastKnownPosition() {
//        return lastKnownPosition;
//    }
//
//    /**
//     * Check if we have a last known position
//     */
//    public boolean hasLastKnownPosition() {
//        return lastKnownPosition != null;
//    }
//
//    /**
//     * Start from last known position instead of configured start position
//     */
//    public void continueFromLastPosition(boolean enable) {
//        if (enable && lastKnownPosition != null) {
//            this.centerPoint = lastKnownPosition;
//            Log.d(TAG, "Continuing from last position: " + lastKnownPosition.getLatitude() + ", " + lastKnownPosition.getLongitude());
//        }
//    }
//
//    public void configure(String callsign, long intervalMs, double speedMps, PathMode mode) {
//        this.callsign = callsign;
//        this.updateInterval = intervalMs;
//        this.speed = speedMps;
//        this.currentMode = mode;
//
//        // Set path color based on mode
//        switch (mode) {
//            case LINE:
//                pathColor = Color.BLUE;
//                break;
//            case CIRCLE:
//                pathColor = Color.GREEN;
//                break;
//            case SQUARE:
//                pathColor = Color.RED;
//                break;
//        }
//
//        Log.d(TAG, "Configured: " + callsign + ", " + intervalMs + "ms, " + speedMps + "m/s, " + mode);
//    }
//
//    /**
//     * Clear all path traces (current and historical)
//     */
//    public void clearAllTraces() {
//        if (mapView != null) {
//            // Remove current path
//            if (currentPathPolyline != null) {
//                mapView.getRootGroup().removeItem(currentPathPolyline);
//                currentPathPolyline = null;
//            }
//
//            // Remove all historical paths
//            for (Polyline polyline : pathHistory) {
//                if (polyline != null) {
//                    mapView.getRootGroup().removeItem(polyline);
//                }
//            }
//            pathHistory.clear();
//        }
//        currentPathPoints.clear();
//        Log.d(TAG, "All traces cleared");
//    }
//
//    public void start() {
//        if (running) {
//            Log.w(TAG, "Already running");
//            return;
//        }
//
//        if (centerPoint == null) {
//            Log.e(TAG, "Cannot start: center point not set");
//            return;
//        }
//
//        // Save current path to history BEFORE starting new one
//        if (currentPathPolyline != null && mapView != null) {
//            pathHistory.add(currentPathPolyline);
//            Log.d(TAG, "Previous path saved to history (total: " + pathHistory.size() + ")");
//        }
//
//        // Clear current path points and create new polyline
//        currentPathPoints.clear();
//        currentPathPolyline = null;
//
//        // Create new polyline for this simulation run
//        if (mapView != null) {
//            currentPathPolyline = new Polyline(callsign + "_path_" + System.currentTimeMillis());
//            currentPathPolyline.setStrokeColor(pathColor);
//            currentPathPolyline.setStrokeWeight(3.0);
//            mapView.getRootGroup().addItem(currentPathPolyline);
//            Log.d(TAG, "New path trace created for: " + callsign);
//        }
//
//        running = true;
//        scheduleNextUpdate();
//        Log.d(TAG, "GPS simulation started");
//    }
//
//    public void stop() {
//        running = false;
//        if (handler != null && updateRunnable != null) {
//            handler.removeCallbacks(updateRunnable);
//        }
//
//        // Save last known position for continuation
//        if (currentPosition != null) {
//            lastKnownPosition = currentPosition;
//            Log.d(TAG, "Last position saved: " + lastKnownPosition.getLatitude() + ", " + lastKnownPosition.getLongitude());
//        }
//
//        // Keep the path on map when stopping (don't remove it)
//        Log.d(TAG, "GPS simulation stopped (path preserved)");
//
//        if (positionListener != null) {
//            positionListener.onSimulationStopped();
//        }
//    }
//
//    public boolean isRunning() {
//        return running;
//    }
//
//    private void resetSimulation() {
//        currentAngle = 0;
//        squareSegment = 0;
//        lineDistance = 0;
//    }
//
//    private void scheduleNextUpdate() {
//        if (!running) {
//            return;
//        }
//
//        updateRunnable = new Runnable() {
//            @Override
//            public void run() {
//                updatePosition();
//                if (running) {
//                    handler.postDelayed(this, updateInterval);
//                }
//            }
//        };
//
//        handler.post(updateRunnable);
//    }
//
//    private void updatePosition() {
//        if (centerPoint == null || positionListener == null) {
//            return;
//        }
//
//        GeoPoint newPosition;
//        double heading;
//
//        switch (currentMode) {
//            case CIRCLE:
//                newPosition = calculateCirclePosition();
//                heading = (currentAngle + 90) % 360; // Tangent to circle
//                // Update angle based on speed and radius
//                double angularVelocityDeg = Math.toDegrees(speed / radius);
//                currentAngle = (currentAngle + angularVelocityDeg * (updateInterval / 1000.0)) % 360;
//                break;
//
//            case SQUARE:
//                newPosition = calculateSquarePosition();
//                heading = squareSegment * 90; // 0, 90, 180, 270
//                break;
//
//            case LINE:
//                newPosition = calculateLinePosition();
//                // Calculate heading based on direction
//                if (lineDistance < lineLength) {
//                    heading = 90; // Moving East
//                } else {
//                    heading = 270; // Moving West (returning)
//                }
//                break;
//
//            default:
//                newPosition = centerPoint;
//                heading = 0;
//        }
//
//        // Store current position
//        currentPosition = newPosition;
//
//        // Add point to current path
//        currentPathPoints.add(newPosition);
//
//        // Limit path points to prevent memory issues
//        if (currentPathPoints.size() > MAX_PATH_POINTS) {
//            currentPathPoints.remove(0);
//        }
//
//        if (currentPathPolyline != null) {
//            GeoPointMetaData[] geoArray = new GeoPointMetaData[currentPathPoints.size()];
//            for (int i = 0; i < currentPathPoints.size(); i++) {
//                geoArray[i] = GeoPointMetaData.wrap(currentPathPoints.get(i));
//            }
//            currentPathPolyline.setPoints(geoArray);
//        }
//
//        positionListener.onPositionUpdate(newPosition, heading, speed);
//    }
//
//    private GeoPoint calculateCirclePosition() {
//        double angleRad = Math.toRadians(currentAngle);
//        double lat = centerPoint.getLatitude() + (radius / 111320.0) * Math.cos(angleRad);
//        double lon = centerPoint.getLongitude() + (radius / (111320.0 * Math.cos(Math.toRadians(centerPoint.getLatitude())))) * Math.sin(angleRad);
//        return new GeoPoint(lat, lon);
//    }
//
//    private GeoPoint calculateSquarePosition() {
//        double sideLength = squareSideLength;
//        double totalPerimeter = sideLength * 4;
//        double distance = (lineDistance % totalPerimeter);
//
//        squareSegment = (int)(distance / sideLength);
//        double segmentProgress = (distance % sideLength) - sideLength / 2;
//
//        double offsetLat = 0;
//        double offsetLon = 0;
//
//        switch (squareSegment) {
//            case 0: // North side, moving East
//                offsetLat = sideLength / 2 / 111320.0;
//                offsetLon = segmentProgress / (111320.0 * Math.cos(Math.toRadians(centerPoint.getLatitude())));
//                break;
//            case 1: // East side, moving South
//                offsetLon = sideLength / 2 / (111320.0 * Math.cos(Math.toRadians(centerPoint.getLatitude())));
//                offsetLat = -segmentProgress / 111320.0;
//                break;
//            case 2: // South side, moving West
//                offsetLat = -sideLength / 2 / 111320.0;
//                offsetLon = -segmentProgress / (111320.0 * Math.cos(Math.toRadians(centerPoint.getLatitude())));
//                break;
//            case 3: // West side, moving North
//                offsetLon = -sideLength / 2 / (111320.0 * Math.cos(Math.toRadians(centerPoint.getLatitude())));
//                offsetLat = segmentProgress / 111320.0;
//                break;
//        }
//
//        lineDistance += speed * (updateInterval / 1000.0);
//
//        return new GeoPoint(
//                centerPoint.getLatitude() + offsetLat,
//                centerPoint.getLongitude() + offsetLon
//        );
//    }
//
//    private GeoPoint calculateLinePosition() {
//        // Dynamic line length - goes out and returns
//        double maxDistance = lineLength * 2;
//
//        // Reset to start when reaching end
//        if (lineDistance >= maxDistance) {
//            lineDistance = 0;
//        }
//
//        // Calculate offset from center
//        double offset;
//        if (lineDistance <= lineLength) {
//            // Moving east (0 to lineLength)
//            offset = lineDistance - lineLength / 2;
//        } else {
//            // Moving west (lineLength to lineLength*2)
//            offset = (lineLength * 2 - lineDistance) - lineLength / 2;
//        }
//
//        double offsetLon = offset / (111320.0 * Math.cos(Math.toRadians(centerPoint.getLatitude())));
//
//        // Update distance for next iteration
//        lineDistance += speed * (updateInterval / 1000.0);
//
//        return new GeoPoint(
//                centerPoint.getLatitude(),
//                centerPoint.getLongitude() + offsetLon
//        );
//    }
//
//    public int getPathHistoryCount() {
//        return pathHistory.size();
//    }
//
//    public void cleanup() {
//        stop();
//        clearAllTraces();
//        positionListener = null;
//        handler = null;
//    }
//
//    public void shutdown() {
//        cleanup();
//    }
//}

package com.atakmap.android.gpssimulator.plugin;

import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.Marker;
import com.atakmap.android.maps.Polyline;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.coremap.maps.coords.GeoPointMetaData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * GPS Simulation Controller
 */
public class GpsSimController {

    private static final String TAG = "GpsSimController";
    private static final int MAX_PATH_POINTS = 1000;
    private static final double METERS_PER_DEG_LAT = 111320.0;

    public enum PathMode {
        LINE, CIRCLE, SQUARE
    }

    public interface PositionListener {
        void onPositionUpdate(GeoPoint position, double heading, double speed);
        void onSimulationStopped();
    }

    // Configuration
    private String callsign = "SIM";
    private PathMode currentMode = PathMode.CIRCLE;
    private double radius = 100.0;
    private double squareSide = 200.0;
    private double lineLength = 500.0;
    private double speed = 5.0;
    private long updateInterval = 1000;

    // Position tracking
    private GeoPoint startPosition;
    private GeoPoint shapeCenter;
    private GeoPoint currentPosition;
    private GeoPoint lastKnownPosition;
    private boolean continueFromLast = false;

    // Simulation state
    private double circleAngle = 0;
    private double pathDistance = 0;
    private boolean lineForward = true;
    private boolean running = false;

    // Map elements
    private MapView mapView;
    private Marker positionMarker;
    private Polyline currentPath;
    private List<GeoPoint> pathPoints = new ArrayList<>();
    private List<Polyline> pathHistory = new ArrayList<>();

    private static final int COLOR_LINE = Color.BLUE;
    private static final int COLOR_CIRCLE = Color.GREEN;
    private static final int COLOR_SQUARE = Color.RED;

    private Handler handler;
    private Runnable updateTask;
    private PositionListener listener;

    public GpsSimController() {
        handler = new Handler(Looper.getMainLooper());
    }

    // Configuration methods
    public void setMapView(MapView mapView) { this.mapView = mapView; }
    public void setPositionListener(PositionListener listener) { this.listener = listener; }
    public void setCallsign(String callsign) { this.callsign = (callsign == null || callsign.isEmpty()) ? "SIM" : callsign; }
    public void setStartPosition(double lat, double lon) { this.startPosition = new GeoPoint(lat, lon); }
    public void setSpeed(double speed) { this.speed = Math.max(0.5, Math.min(100.0, speed)); }
    public void setUpdateInterval(long ms) { this.updateInterval = Math.max(200, ms); }
    public void setRadius(double meters) { this.radius = Math.max(10, Math.min(10000, meters)); }
    public void setSquareSide(double meters) { this.squareSide = Math.max(10, Math.min(10000, meters)); }
    public void setLineLength(double meters) { this.lineLength = Math.max(10, Math.min(50000, meters)); }
    public void setMode(PathMode mode) { this.currentMode = mode; }
    public void setContinueFromLast(boolean enable) { this.continueFromLast = enable; }
    public GeoPoint getLastKnownPosition() { return lastKnownPosition; }
    public boolean hasLastKnownPosition() { return lastKnownPosition != null; }
    public boolean isRunning() { return running; }

    public void start() {
        if (running) return;

        // Determine shape center
        if (continueFromLast && lastKnownPosition != null) {
            shapeCenter = calculateCenterFromPosition(lastKnownPosition);
        } else if (startPosition != null) {
            shapeCenter = startPosition;
        } else {
            Log.e(TAG, "No start position");
            return;
        }

        // Reset state
        circleAngle = 0;
        pathDistance = 0;
        lineForward = true;

        // Archive current path
        if (currentPath != null && mapView != null) {
            pathHistory.add(currentPath);
        }

        // Create new path
        pathPoints.clear();
        if (continueFromLast && lastKnownPosition != null) {
            pathPoints.add(lastKnownPosition);
        }
        createNewPath();
        removeMarker();

        running = true;
        scheduleUpdate();
    }

    public void stop() {
        running = false;
        if (handler != null && updateTask != null) {
            handler.removeCallbacks(updateTask);
        }
        if (currentPosition != null) {
            lastKnownPosition = currentPosition;
        }
        if (listener != null) {
            listener.onSimulationStopped();
        }
    }

    public void clearAllTraces() {
        if (mapView == null) return;

        if (currentPath != null) {
            mapView.getRootGroup().removeItem(currentPath);
            currentPath = null;
        }

        for (Polyline p : pathHistory) {
            mapView.getRootGroup().removeItem(p);
        }
        pathHistory.clear();
        pathPoints.clear();
        removeMarker();
    }

    public void shutdown() {
        stop();
        clearAllTraces();
        listener = null;
        handler = null;
    }

    private GeoPoint calculateCenterFromPosition(GeoPoint pos) {
        double lat = pos.getLatitude();
        double lon = pos.getLongitude();
        double lonFactor = METERS_PER_DEG_LAT * Math.cos(Math.toRadians(lat));

        switch (currentMode) {
            case CIRCLE:
                return new GeoPoint(lat - radius / METERS_PER_DEG_LAT, lon);
            case SQUARE:
                double half = squareSide / 2.0;
                return new GeoPoint(lat - half / METERS_PER_DEG_LAT, lon + half / lonFactor);
            case LINE:
                double halfLen = lineLength / 2.0;
                return new GeoPoint(lat, lon + halfLen / lonFactor);
            default:
                return pos;
        }
    }

    private void scheduleUpdate() {
        if (!running) return;

        updateTask = () -> {
            if (running) {
                updatePosition();
                handler.postDelayed(updateTask, updateInterval);
            }
        };
        handler.post(updateTask);
    }

    private void updatePosition() {
        if (shapeCenter == null || listener == null) return;

        GeoPoint newPos;
        double heading;
        double dt = updateInterval / 1000.0;

        switch (currentMode) {
            case CIRCLE:
                newPos = calculateCirclePosition();
                heading = (circleAngle + 90) % 360;
                double angularSpeed = Math.toDegrees(speed / radius);
                circleAngle = (circleAngle + angularSpeed * dt) % 360;
                break;
            case SQUARE:
                newPos = calculateSquarePosition(dt);
                heading = getSquareHeading();
                break;
            case LINE:
                newPos = calculateLinePosition(dt);
                heading = lineForward ? 90 : 270;
                break;
            default:
                newPos = shapeCenter;
                heading = 0;
        }

        currentPosition = newPos;

        pathPoints.add(newPos);
        if (pathPoints.size() > MAX_PATH_POINTS) {
            pathPoints.remove(0);
        }
        updatePath();
        updateMarker(newPos, heading);

        listener.onPositionUpdate(newPos, heading, speed);
    }

    private GeoPoint calculateCirclePosition() {
        double rad = Math.toRadians(circleAngle);
        double lat = shapeCenter.getLatitude() + (radius / METERS_PER_DEG_LAT) * Math.cos(rad);
        double lonFactor = METERS_PER_DEG_LAT * Math.cos(Math.toRadians(shapeCenter.getLatitude()));
        double lon = shapeCenter.getLongitude() + (radius / lonFactor) * Math.sin(rad);
        return new GeoPoint(lat, lon);
    }

    private GeoPoint calculateSquarePosition(double dt) {
        double half = squareSide / 2.0;
        double perimeter = squareSide * 4;
        double dist = pathDistance % perimeter;
        int segment = (int) (dist / squareSide);
        double progress = dist % squareSide;

        double latFactor = METERS_PER_DEG_LAT;
        double lonFactor = METERS_PER_DEG_LAT * Math.cos(Math.toRadians(shapeCenter.getLatitude()));

        double offsetLat = 0, offsetLon = 0;

        switch (segment) {
            case 0: offsetLat = half / latFactor; offsetLon = (-half + progress) / lonFactor; break;
            case 1: offsetLon = half / lonFactor; offsetLat = (half - progress) / latFactor; break;
            case 2: offsetLat = -half / latFactor; offsetLon = (half - progress) / lonFactor; break;
            case 3: offsetLon = -half / lonFactor; offsetLat = (-half + progress) / latFactor; break;
        }

        pathDistance += speed * dt;
        return new GeoPoint(shapeCenter.getLatitude() + offsetLat, shapeCenter.getLongitude() + offsetLon);
    }

    private double getSquareHeading() {
        double perimeter = squareSide * 4;
        int segment = (int) ((pathDistance % perimeter) / squareSide);
        switch (segment) {
            case 0: return 90;
            case 1: return 180;
            case 2: return 270;
            case 3: return 0;
            default: return 0;
        }
    }

    private GeoPoint calculateLinePosition(double dt) {
        double half = lineLength / 2.0;

        if (lineForward && pathDistance >= lineLength) {
            lineForward = false;
        } else if (!lineForward && pathDistance <= 0) {
            lineForward = true;
        }

        pathDistance += (lineForward ? 1 : -1) * speed * dt;
        pathDistance = Math.max(0, Math.min(lineLength, pathDistance));

        double offset = pathDistance - half;
        double lonFactor = METERS_PER_DEG_LAT * Math.cos(Math.toRadians(shapeCenter.getLatitude()));

        return new GeoPoint(shapeCenter.getLatitude(), shapeCenter.getLongitude() + offset / lonFactor);
    }

    private int getPathColor() {
        switch (currentMode) {
            case LINE: return COLOR_LINE;
            case CIRCLE: return COLOR_CIRCLE;
            case SQUARE: return COLOR_SQUARE;
            default: return COLOR_CIRCLE;
        }
    }

    private void createNewPath() {
        if (mapView == null) return;

        String uid = callsign + "_path_" + System.currentTimeMillis();
        currentPath = new Polyline(uid);
        currentPath.setStrokeColor(getPathColor());
        currentPath.setStrokeWeight(3.0);
        mapView.getRootGroup().addItem(currentPath);
    }

    private void updatePath() {
        if (currentPath == null || pathPoints.isEmpty()) return;

        GeoPointMetaData[] points = new GeoPointMetaData[pathPoints.size()];
        for (int i = 0; i < pathPoints.size(); i++) {
            points[i] = GeoPointMetaData.wrap(pathPoints.get(i));
        }
        currentPath.setPoints(points);
    }

    private void updateMarker(GeoPoint position, double heading) {
        if (mapView == null) return;

        try {
            if (positionMarker == null) {
                String uid = "gpssim_" + UUID.randomUUID().toString();
                positionMarker = new Marker(position, uid);

                // Use friendly ground unit type
                positionMarker.setType("a-f-G-U-C-I");
                positionMarker.setTitle(callsign);
                positionMarker.setMetaString("callsign", callsign);
                positionMarker.setShowLabel(true);
                positionMarker.setMetaBoolean("labels_on", true);
                positionMarker.setMetaInteger("color", getPathColor());
                positionMarker.setMetaBoolean("readiness", true);
                positionMarker.setMetaBoolean("archive", false);
                positionMarker.setMetaBoolean("movable", false);
                positionMarker.setMetaBoolean("removable", true);
                positionMarker.setMetaString("how", "m-g");

                mapView.getRootGroup().addItem(positionMarker);
            }

            positionMarker.setPoint(GeoPointMetaData.wrap(position));
            positionMarker.setTrack(heading, speed);

        } catch (Exception e) {
            Log.e(TAG, "Marker error: " + e.getMessage());
        }
    }

    private void removeMarker() {
        if (positionMarker != null && mapView != null) {
            try {
                mapView.getRootGroup().removeItem(positionMarker);
            } catch (Exception e) {
                Log.e(TAG, "Remove marker error: " + e.getMessage());
            }
            positionMarker = null;
        }
    }
}