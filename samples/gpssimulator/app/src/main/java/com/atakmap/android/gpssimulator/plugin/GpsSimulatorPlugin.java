//package com.atakmap.android.gpssimulator.plugin;
//
//import android.content.Context;
//import android.view.View;
//import android.widget.Button;
//import android.widget.CheckBox;
//import android.widget.EditText;
//import android.widget.TextView;
//import android.widget.Toast;
//
//import com.atak.plugins.impl.PluginContextProvider;
//import com.atak.plugins.impl.PluginLayoutInflater;
//import com.atakmap.android.maps.MapView;
//import com.atakmap.coremap.maps.coords.GeoPoint;
//
//import gov.tak.api.plugin.IPlugin;
//import gov.tak.api.plugin.IServiceController;
//import gov.tak.api.ui.IHostUIService;
//import gov.tak.api.ui.Pane;
//import gov.tak.api.ui.PaneBuilder;
//import gov.tak.api.ui.ToolbarItem;
//import gov.tak.api.ui.ToolbarItemAdapter;
//import gov.tak.platform.marshal.MarshalManager;
//
//import java.util.Locale;
//
///**
// * GPS Simulator Plugin for ATAK
// * Simulates GPS movement in Circle, Line, and Square patterns
// */
//public class GpsSimulatorPlugin implements IPlugin {
//
//    private static final String TAG = "GpsSimulatorPlugin";
//
//    IServiceController serviceController;
//    Context pluginContext;
//    IHostUIService uiService;
//    ToolbarItem toolbarItem;
//
//    // Panes
//    Pane gpsSimPane;
//
//    // GPS Simulation controller
//    private GpsSimController gpsSimController;
//
//    public GpsSimulatorPlugin(IServiceController serviceController) {
//        this.serviceController = serviceController;
//        final PluginContextProvider ctxProvider = serviceController
//                .getService(PluginContextProvider.class);
//        if (ctxProvider != null) {
//            pluginContext = ctxProvider.getPluginContext();
//            pluginContext.setTheme(R.style.ATAKPluginTheme);
//        }
//
//        uiService = serviceController.getService(IHostUIService.class);
//
//        // Create toolbar button
//        toolbarItem = new ToolbarItem.Builder(
//                pluginContext.getString(R.string.app_name),
//                MarshalManager.marshal(
//                        pluginContext.getResources().getDrawable(R.drawable.ic_launcher),
//                        android.graphics.drawable.Drawable.class,
//                        gov.tak.api.commons.graphics.Bitmap.class))
//                .setListener(new ToolbarItemAdapter() {
//                    @Override
//                    public void onClick(ToolbarItem item) {
//                        showGpsSimPane();
//                    }
//                })
//                .build();
//    }
//
//    @Override
//    public void onStart() {
//        if (uiService == null) return;
//        uiService.addToolbarItem(toolbarItem);
//    }
//
//    @Override
//    public void onStop() {
//        if (uiService == null) return;
//        uiService.removeToolbarItem(toolbarItem);
//
//        // Cleanup
//        if (gpsSimController != null) {
//            gpsSimController.shutdown();
//            gpsSimController = null;
//        }
//    }
//
//    // ==================== GPS SIMULATION PANE ====================
//
//    private void showGpsSimPane() {
//        if (gpsSimPane == null) {
//            gpsSimPane = new PaneBuilder(PluginLayoutInflater.inflate(pluginContext,
//                    R.layout.gps_sim_layout, null))
//                    .setMetaValue(Pane.RELATIVE_LOCATION, Pane.Location.Default)
//                    .setMetaValue(Pane.PREFERRED_WIDTH_RATIO, 0.5D)
//                    .setMetaValue(Pane.PREFERRED_HEIGHT_RATIO, 0.75D)
//                    .build();
//        }
//
//        if (!uiService.isPaneVisible(gpsSimPane)) {
//            uiService.showPane(gpsSimPane, null);
//        }
//
//        View gpsView = MarshalManager.marshal(gpsSimPane, Pane.class, View.class);
//        final MapView mapView = MapView.getMapView();
//
//        final EditText callsignEntry = gpsView.findViewById(R.id.callsignEntry);
//        final EditText startLatEntry = gpsView.findViewById(R.id.startLatEntry);
//        final EditText startLonEntry = gpsView.findViewById(R.id.startLonEntry);
//        final Button useCurrentPosBtn = gpsView.findViewById(R.id.useCurrentPosBtn);
//        final CheckBox continueFromLastCheckbox = gpsView.findViewById(R.id.continueFromLastCheckbox);
//        final TextView lastPositionInfo = gpsView.findViewById(R.id.lastPositionInfo);
//        final EditText intervalEntry = gpsView.findViewById(R.id.intervalEntry);
//        final EditText speedEntry = gpsView.findViewById(R.id.speedEntry);
//        final EditText radiusEntry = gpsView.findViewById(R.id.radiusEntry);
//        final EditText squareSideEntry = gpsView.findViewById(R.id.squareSideEntry);
//        final EditText lineLengthEntry = gpsView.findViewById(R.id.lineLengthEntry);
//        final Button lineModeBtn = gpsView.findViewById(R.id.lineModeBtn);
//        final Button circleModeBtn = gpsView.findViewById(R.id.circleModeBtn);
//        final Button squareModeBtn = gpsView.findViewById(R.id.squareModeBtn);
//        final Button clearTraceBtn = gpsView.findViewById(R.id.clearTraceBtn);
//        final Button startStopBtn = gpsView.findViewById(R.id.startStopBtn);
//        final TextView statusText = gpsView.findViewById(R.id.statusText);
//        final TextView positionText = gpsView.findViewById(R.id.positionText);
//        final TextView velocityText = gpsView.findViewById(R.id.velocityText);
//        final TextView courseText = gpsView.findViewById(R.id.courseText);
//
//        final GpsSimController.PathMode[] currentMode = {GpsSimController.PathMode.CIRCLE};
//
//        // Initialize controller if needed
//        if (gpsSimController == null) {
//            gpsSimController = new GpsSimController();
//        }
//
//        // Update last position info
//        updateLastPositionInfo();
//
//        final Runnable updateModeButtons = new Runnable() {
//            @Override
//            public void run() {
//                switch (currentMode[0]) {
//                    case LINE:
//                        lineModeBtn.setText(R.string.line_mode_selected);
//                        circleModeBtn.setText(R.string.circle_mode);
//                        squareModeBtn.setText(R.string.square_mode);
//                        break;
//                    case CIRCLE:
//                        lineModeBtn.setText(R.string.line_mode);
//                        circleModeBtn.setText(R.string.circle_mode_selected);
//                        squareModeBtn.setText(R.string.square_mode);
//                        break;
//                    case SQUARE:
//                        lineModeBtn.setText(R.string.line_mode);
//                        circleModeBtn.setText(R.string.circle_mode);
//                        squareModeBtn.setText(R.string.square_mode_selected);
//                        break;
//                }
//            }
//        };
//
//        updateModeButtons.run();
//
//        // Update last position info display
//        final Runnable updateLastPositionInfoRunnable = new Runnable() {
//            @Override
//            public void run() {
//                if (gpsSimController != null && gpsSimController.hasLastKnownPosition()) {
//                    GeoPoint lastPos = gpsSimController.getLastKnownPosition();
//                    String posInfo = String.format(Locale.US,
//                            pluginContext.getString(R.string.last_position_info),
//                            lastPos.getLatitude(), lastPos.getLongitude());
//                    lastPositionInfo.setText(posInfo);
//                    lastPositionInfo.setTextColor(0xFF4CAF50);
//                    continueFromLastCheckbox.setEnabled(true);
//                } else {
//                    lastPositionInfo.setText(R.string.no_last_position);
//                    lastPositionInfo.setTextColor(0xFF888888);
//                    continueFromLastCheckbox.setEnabled(false);
//                    continueFromLastCheckbox.setChecked(false);
//                }
//            }
//        };
//
//        updateLastPositionInfoRunnable.run();
//
//        // Checkbox listener - disable/enable position fields
//        continueFromLastCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
//            startLatEntry.setEnabled(!isChecked);
//            startLonEntry.setEnabled(!isChecked);
//            useCurrentPosBtn.setEnabled(!isChecked);
//        });
//
//        useCurrentPosBtn.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                if (mapView != null) {
//                    GeoPoint center = mapView.getPoint().get();
//                    startLatEntry.setText(String.format(Locale.US, "%.6f", center.getLatitude()));
//                    startLonEntry.setText(String.format(Locale.US, "%.6f", center.getLongitude()));
//                    Toast.makeText(pluginContext, R.string.toast_using_map_center, Toast.LENGTH_SHORT).show();
//                }
//            }
//        });
//
//        lineModeBtn.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                currentMode[0] = GpsSimController.PathMode.LINE;
//                updateModeButtons.run();
//                Toast.makeText(pluginContext, R.string.toast_mode_line, Toast.LENGTH_SHORT).show();
//            }
//        });
//
//        circleModeBtn.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                currentMode[0] = GpsSimController.PathMode.CIRCLE;
//                updateModeButtons.run();
//                Toast.makeText(pluginContext, R.string.toast_mode_circle, Toast.LENGTH_SHORT).show();
//            }
//        });
//
//        squareModeBtn.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                currentMode[0] = GpsSimController.PathMode.SQUARE;
//                updateModeButtons.run();
//                Toast.makeText(pluginContext, R.string.toast_mode_square, Toast.LENGTH_SHORT).show();
//            }
//        });
//
//        if (clearTraceBtn != null) {
//            clearTraceBtn.setOnClickListener(new View.OnClickListener() {
//                @Override
//                public void onClick(View v) {
//                    if (gpsSimController != null) {
//                        gpsSimController.clearAllTraces();
//                        Toast.makeText(pluginContext, R.string.toast_all_traces_cleared, Toast.LENGTH_SHORT).show();
//                    }
//                }
//            });
//        }
//
//        startStopBtn.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                try {
//                    if (gpsSimController != null && gpsSimController.isRunning()) {
//                        gpsSimController.stop();
//                        startStopBtn.setText(R.string.start_simulation);
//                        statusText.setText(R.string.status_stopped);
//                        statusText.setTextColor(0xFF888888);
//
//                        // Re-enable all controls
//                        callsignEntry.setEnabled(true);
//                        startLatEntry.setEnabled(true);
//                        startLonEntry.setEnabled(true);
//                        useCurrentPosBtn.setEnabled(true);
//                        continueFromLastCheckbox.setEnabled(true);
//                        intervalEntry.setEnabled(true);
//                        speedEntry.setEnabled(true);
//                        radiusEntry.setEnabled(true);
//                        squareSideEntry.setEnabled(true);
//                        lineLengthEntry.setEnabled(true);
//                        lineModeBtn.setEnabled(true);
//                        circleModeBtn.setEnabled(true);
//                        squareModeBtn.setEnabled(true);
//
//                        // Update last position info
//                        updateLastPositionInfoRunnable.run();
//                        return;
//                    }
//
//                    String callsign = callsignEntry.getText().toString().trim();
//                    if (callsign.isEmpty()) {
//                        callsign = pluginContext.getString(R.string.callsign_default);
//                    }
//
//                    // Check if continuing from last position
//                    boolean continueFromLast = continueFromLastCheckbox.isChecked();
//                    double startLat, startLon;
//
//                    if (continueFromLast && gpsSimController.hasLastKnownPosition()) {
//                        GeoPoint lastPos = gpsSimController.getLastKnownPosition();
//                        startLat = lastPos.getLatitude();
//                        startLon = lastPos.getLongitude();
//                        Toast.makeText(pluginContext, R.string.toast_continuing_from_last, Toast.LENGTH_SHORT).show();
//                    } else {
//                        startLat = Double.parseDouble(startLatEntry.getText().toString().trim());
//                        startLon = Double.parseDouble(startLonEntry.getText().toString().trim());
//                        Toast.makeText(pluginContext, R.string.toast_starting_fresh, Toast.LENGTH_SHORT).show();
//                    }
//
//                    long intervalMs = Long.parseLong(intervalEntry.getText().toString().trim());
//                    double speedMps = Double.parseDouble(speedEntry.getText().toString().trim());
//                    double radius = Double.parseDouble(radiusEntry.getText().toString().trim());
//                    double squareSide = Double.parseDouble(squareSideEntry.getText().toString().trim());
//                    double lineLength = Double.parseDouble(lineLengthEntry.getText().toString().trim());
//
//                    if (intervalMs < 200) {
//                        Toast.makeText(pluginContext, R.string.toast_interval_too_short, Toast.LENGTH_SHORT).show();
//                        return;
//                    }
//                    if (speedMps < 0.5 || speedMps > 100) {
//                        Toast.makeText(pluginContext, R.string.toast_speed_invalid, Toast.LENGTH_SHORT).show();
//                        return;
//                    }
//
//                    gpsSimController.setMapView(mapView);
//                    gpsSimController.setStartPosition(startLat, startLon);
//                    gpsSimController.setCircleRadius(radius);
//                    gpsSimController.setSquareSideLength(squareSide);
//                    gpsSimController.setLineLength(lineLength); // Set configurable line length
//
//                    gpsSimController.setPositionListener(new GpsSimController.PositionListener() {
//                        @Override
//                        public void onPositionUpdate(GeoPoint position, double heading, double speed) {
//                            // Use string format resources for dynamic text
//                            String positionStr = String.format(Locale.US,
//                                    pluginContext.getString(R.string.position_format),
//                                    position.getLatitude(), position.getLongitude());
//                            positionText.setText(positionStr);
//
//                            String velocityStr = String.format(Locale.US,
//                                    pluginContext.getString(R.string.velocity_format),
//                                    speed);
//                            velocityText.setText(velocityStr);
//
//                            String courseStr = String.format(Locale.US,
//                                    pluginContext.getString(R.string.course_format),
//                                    heading);
//                            courseText.setText(courseStr);
//                        }
//
//                        @Override
//                        public void onSimulationStopped() {
//                            statusText.setText(R.string.status_stopped);
//                            statusText.setTextColor(0xFF888888);
//                        }
//                    });
//
//                    gpsSimController.configure(callsign, intervalMs, speedMps, currentMode[0]);
//                    gpsSimController.start();
//
//                    startStopBtn.setText(R.string.stop_simulation);
//
//                    // Use string format for status with mode
//                    String statusStr = String.format(Locale.US,
//                            pluginContext.getString(R.string.status_running),
//                            currentMode[0].name());
//                    statusText.setText(statusStr);
//                    statusText.setTextColor(0xFF4CAF50);
//
//                    // Disable controls during simulation
//                    callsignEntry.setEnabled(false);
//                    startLatEntry.setEnabled(false);
//                    startLonEntry.setEnabled(false);
//                    useCurrentPosBtn.setEnabled(false);
//                    continueFromLastCheckbox.setEnabled(false);
//                    intervalEntry.setEnabled(false);
//                    speedEntry.setEnabled(false);
//                    radiusEntry.setEnabled(false);
//                    squareSideEntry.setEnabled(false);
//                    lineLengthEntry.setEnabled(false);
//                    lineModeBtn.setEnabled(false);
//                    circleModeBtn.setEnabled(false);
//                    squareModeBtn.setEnabled(false);
//
//                } catch (NumberFormatException e) {
//                    Toast.makeText(pluginContext, R.string.toast_invalid_number, Toast.LENGTH_SHORT).show();
//                } catch (Exception e) {
//                    // Use string format for error message
//                    String errorMsg = String.format(Locale.US,
//                            pluginContext.getString(R.string.toast_error),
//                            e.getMessage());
//                    Toast.makeText(pluginContext, errorMsg, Toast.LENGTH_LONG).show();
//                }
//            }
//        });
//    }
//
//    private void updateLastPositionInfo() {
//        // This will be called when pane is shown to update last position display
//    }
//}

package com.atakmap.android.gpssimulator.plugin;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.atak.plugins.impl.PluginContextProvider;
import com.atak.plugins.impl.PluginLayoutInflater;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.Marker;
import com.atakmap.coremap.maps.coords.GeoPoint;

import gov.tak.api.plugin.IPlugin;
import gov.tak.api.plugin.IServiceController;
import gov.tak.api.ui.IHostUIService;
import gov.tak.api.ui.Pane;
import gov.tak.api.ui.PaneBuilder;
import gov.tak.api.ui.ToolbarItem;
import gov.tak.api.ui.ToolbarItemAdapter;
import gov.tak.platform.marshal.MarshalManager;

import java.util.Locale;

/**
 * GPS Simulator Plugin - Clean Implementation
 */
public class GpsSimulatorPlugin implements IPlugin {

    private static final String TAG = "GpsSimulatorPlugin";

    // Colors
    private static final int COLOR_SELECTED = 0xFF4CAF50;
    private static final int COLOR_UNSELECTED = 0xFF888888;

    private IServiceController serviceController;
    private Context pluginContext;
    private IHostUIService uiService;
    private ToolbarItem toolbarItem;
    private Pane mainPane;
    private GpsSimController controller;

    // State tracking
    private boolean useGps = true;
    private GpsSimController.PathMode selectedMode = GpsSimController.PathMode.CIRCLE;

    public GpsSimulatorPlugin(IServiceController serviceController) {
        this.serviceController = serviceController;

        PluginContextProvider ctxProvider = serviceController.getService(PluginContextProvider.class);
        if (ctxProvider != null) {
            pluginContext = ctxProvider.getPluginContext();
            pluginContext.setTheme(R.style.ATAKPluginTheme);
        }

        uiService = serviceController.getService(IHostUIService.class);

        toolbarItem = new ToolbarItem.Builder(
                pluginContext.getString(R.string.app_name),
                MarshalManager.marshal(
                        pluginContext.getResources().getDrawable(R.drawable.ic_launcher),
                        android.graphics.drawable.Drawable.class,
                        gov.tak.api.commons.graphics.Bitmap.class))
                .setListener(new ToolbarItemAdapter() {
                    @Override
                    public void onClick(ToolbarItem item) {
                        showMainPane();
                    }
                })
                .build();
    }

    @Override
    public void onStart() {
        if (uiService != null) {
            uiService.addToolbarItem(toolbarItem);
        }
    }

    @Override
    public void onStop() {
        if (uiService != null) {
            uiService.removeToolbarItem(toolbarItem);
        }
        if (controller != null) {
            controller.shutdown();
            controller = null;
        }
    }

    private GeoPoint getGpsLocation() {
        MapView mapView = MapView.getMapView();
        if (mapView != null) {
            Marker self = mapView.getSelfMarker();
            if (self != null) {
                GeoPoint pt = self.getPoint();
                if (pt != null && pt.isValid()) {
                    return pt;
                }
            }
        }
        return null;
    }

    private GeoPoint getMapCenter() {
        MapView mapView = MapView.getMapView();
        if (mapView != null) {
            return mapView.getPoint().get();
        }
        return null;
    }

    private void showMainPane() {
        if (mainPane == null) {
            mainPane = new PaneBuilder(PluginLayoutInflater.inflate(pluginContext,
                    R.layout.gps_sim_layout, null))
                    .setMetaValue(Pane.RELATIVE_LOCATION, Pane.Location.Default)
                    .setMetaValue(Pane.PREFERRED_WIDTH_RATIO, 0.5D)
                    .setMetaValue(Pane.PREFERRED_HEIGHT_RATIO, 0.8D)
                    .build();
        }

        if (!uiService.isPaneVisible(mainPane)) {
            uiService.showPane(mainPane, null);
        }

        setupUI();
    }

    private void setupUI() {
        View root = MarshalManager.marshal(mainPane, Pane.class, View.class);
        MapView mapView = MapView.getMapView();

        if (controller == null) {
            controller = new GpsSimController();
        }

        // Get UI elements
        EditText callsignInput = root.findViewById(R.id.callsignEntry);
        EditText latInput = root.findViewById(R.id.startLatEntry);
        EditText lonInput = root.findViewById(R.id.startLonEntry);
        Button gpsBtn = root.findViewById(R.id.useGpsBtn);
        Button mapCenterBtn = root.findViewById(R.id.useMapCenterBtn);
        TextView sourceText = root.findViewById(R.id.positionSourceText);
        CheckBox continueCheck = root.findViewById(R.id.continueFromLastCheckbox);
        TextView lastPosInfo = root.findViewById(R.id.lastPositionInfo);
        EditText speedInput = root.findViewById(R.id.speedEntry);
        EditText intervalInput = root.findViewById(R.id.intervalEntry);
        EditText radiusInput = root.findViewById(R.id.radiusEntry);
        EditText squareInput = root.findViewById(R.id.squareSideEntry);
        EditText lineInput = root.findViewById(R.id.lineLengthEntry);
        Button lineBtn = root.findViewById(R.id.lineModeBtn);
        Button circleBtn = root.findViewById(R.id.circleModeBtn);
        Button squareBtn = root.findViewById(R.id.squareModeBtn);
        TextView modeText = root.findViewById(R.id.modeIndicatorText);
        Button clearBtn = root.findViewById(R.id.clearTraceBtn);
        Button startStopBtn = root.findViewById(R.id.startStopBtn);
        TextView statusText = root.findViewById(R.id.statusText);
        TextView positionText = root.findViewById(R.id.positionText);
        TextView velocityText = root.findViewById(R.id.velocityText);
        TextView courseText = root.findViewById(R.id.courseText);

        // Initialize position
        GeoPoint pos = getGpsLocation();
        if (pos != null) {
            setCoordinates(latInput, lonInput, pos);
            useGps = true;
        } else {
            pos = getMapCenter();
            if (pos != null) {
                setCoordinates(latInput, lonInput, pos);
            }
            useGps = false;
        }
        updateSourceIndicator(sourceText);
        updateModeIndicator(modeText);
        updateLastPositionInfo(lastPosInfo, continueCheck);

        // GPS button
        gpsBtn.setOnClickListener(v -> {
            GeoPoint gps = getGpsLocation();
            if (gps != null) {
                setCoordinates(latInput, lonInput, gps);
                useGps = true;
                updateSourceIndicator(sourceText);
            } else {
                toast(R.string.error_gps_unavailable);
            }
        });

        // Map Center button
        mapCenterBtn.setOnClickListener(v -> {
            GeoPoint center = getMapCenter();
            if (center != null) {
                setCoordinates(latInput, lonInput, center);
                useGps = false;
                updateSourceIndicator(sourceText);
            }
        });

        // Continue checkbox
        continueCheck.setOnCheckedChangeListener((btn, checked) -> {
            latInput.setEnabled(!checked);
            lonInput.setEnabled(!checked);
            gpsBtn.setEnabled(!checked);
            mapCenterBtn.setEnabled(!checked);
            latInput.setAlpha(checked ? 0.5f : 1.0f);
            lonInput.setAlpha(checked ? 0.5f : 1.0f);

            if (checked) {
                sourceText.setText("Source: Last Position");
                sourceText.setTextColor(0xFFFF9800); // Orange
            } else {
                updateSourceIndicator(sourceText);
            }
        });

        // Mode buttons
        lineBtn.setOnClickListener(v -> {
            selectedMode = GpsSimController.PathMode.LINE;
            updateModeIndicator(modeText);
        });

        circleBtn.setOnClickListener(v -> {
            selectedMode = GpsSimController.PathMode.CIRCLE;
            updateModeIndicator(modeText);
        });

        squareBtn.setOnClickListener(v -> {
            selectedMode = GpsSimController.PathMode.SQUARE;
            updateModeIndicator(modeText);
        });

        // Clear button
        clearBtn.setOnClickListener(v -> {
            if (controller != null) {
                controller.clearAllTraces();
                toast(R.string.info_traces_cleared);
            }
        });

        // Start/Stop button
        startStopBtn.setOnClickListener(v -> {
            if (controller != null && controller.isRunning()) {
                // Stop
                controller.stop();
                startStopBtn.setText(R.string.btn_start);
                statusText.setText(R.string.status_stopped);
                statusText.setTextColor(COLOR_UNSELECTED);

                setInputsEnabled(true, callsignInput, latInput, lonInput, gpsBtn, mapCenterBtn,
                        continueCheck, speedInput, intervalInput, radiusInput, squareInput,
                        lineInput, lineBtn, circleBtn, squareBtn);

                updateLastPositionInfo(lastPosInfo, continueCheck);
            } else {
                // Start
                startSimulation(mapView, callsignInput, latInput, lonInput, continueCheck,
                        speedInput, intervalInput, radiusInput, squareInput, lineInput,
                        startStopBtn, statusText, positionText, velocityText, courseText,
                        gpsBtn, mapCenterBtn, lineBtn, circleBtn, squareBtn, lastPosInfo);
            }
        });
    }

    private void setCoordinates(EditText lat, EditText lon, GeoPoint pos) {
        lat.setText(String.format(Locale.US, "%.6f", pos.getLatitude()));
        lon.setText(String.format(Locale.US, "%.6f", pos.getLongitude()));
    }

    private void updateSourceIndicator(TextView text) {
        if (useGps) {
            text.setText("Source: GPS");
            text.setTextColor(COLOR_SELECTED);
        } else {
            text.setText("Source: Map Center");
            text.setTextColor(0xFF2196F3); // Blue
        }
    }

    private void updateModeIndicator(TextView text) {
        switch (selectedMode) {
            case LINE:
                text.setText("Selected: Line (Blue)");
                text.setTextColor(Color.BLUE);
                break;
            case CIRCLE:
                text.setText("Selected: Circle (Green)");
                text.setTextColor(COLOR_SELECTED);
                break;
            case SQUARE:
                text.setText("Selected: Square (Red)");
                text.setTextColor(Color.RED);
                break;
        }
    }

    private void updateLastPositionInfo(TextView info, CheckBox checkbox) {
        if (controller != null && controller.hasLastKnownPosition()) {
            GeoPoint last = controller.getLastKnownPosition();
            info.setText(String.format(Locale.US,
                    pluginContext.getString(R.string.last_position_format),
                    last.getLatitude(), last.getLongitude()));
            info.setTextColor(COLOR_SELECTED);
            checkbox.setEnabled(true);
        } else {
            info.setText(R.string.no_last_position);
            info.setTextColor(0xFF666666);
            checkbox.setEnabled(false);
            checkbox.setChecked(false);
        }
    }

    private void startSimulation(MapView mapView, EditText callsignInput,
                                 EditText latInput, EditText lonInput, CheckBox continueCheck,
                                 EditText speedInput, EditText intervalInput, EditText radiusInput,
                                 EditText squareInput, EditText lineInput, Button startStopBtn,
                                 TextView statusText, TextView positionText, TextView velocityText,
                                 TextView courseText, Button gpsBtn, Button mapCenterBtn,
                                 Button lineBtn, Button circleBtn, Button squareBtn, TextView lastPosInfo) {

        try {
            String callsign = callsignInput.getText().toString().trim();
            if (callsign.isEmpty()) callsign = "SIM-1";

            boolean continueFromLast = continueCheck.isChecked() && controller.hasLastKnownPosition();

            double lat, lon;
            if (continueFromLast) {
                GeoPoint last = controller.getLastKnownPosition();
                lat = last.getLatitude();
                lon = last.getLongitude();
            } else {
                String latStr = latInput.getText().toString().trim();
                String lonStr = lonInput.getText().toString().trim();

                if (latStr.isEmpty() || lonStr.isEmpty()) {
                    toast(R.string.error_invalid_coordinates);
                    return;
                }

                lat = Double.parseDouble(latStr);
                lon = Double.parseDouble(lonStr);

                if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                    toast(R.string.error_invalid_coordinates);
                    return;
                }
            }

            double speed = Double.parseDouble(speedInput.getText().toString().trim());
            long interval = Long.parseLong(intervalInput.getText().toString().trim());
            double radius = Double.parseDouble(radiusInput.getText().toString().trim());
            double square = Double.parseDouble(squareInput.getText().toString().trim());
            double line = Double.parseDouble(lineInput.getText().toString().trim());

            if (speed < 0.5 || speed > 100) {
                toast(R.string.error_speed_range);
                return;
            }
            if (interval < 200) {
                toast(R.string.error_interval_min);
                return;
            }

            // Configure
            controller.setMapView(mapView);
            controller.setCallsign(callsign);
            controller.setStartPosition(lat, lon);
            controller.setSpeed(speed);
            controller.setUpdateInterval(interval);
            controller.setRadius(radius);
            controller.setSquareSide(square);
            controller.setLineLength(line);
            controller.setMode(selectedMode);
            controller.setContinueFromLast(continueFromLast);

            controller.setPositionListener(new GpsSimController.PositionListener() {
                @Override
                public void onPositionUpdate(GeoPoint position, double heading, double spd) {
                    positionText.setText(String.format(Locale.US,
                            pluginContext.getString(R.string.format_position),
                            position.getLatitude(), position.getLongitude()));
                    velocityText.setText(String.format(Locale.US,
                            pluginContext.getString(R.string.format_velocity), spd));
                    courseText.setText(String.format(Locale.US,
                            pluginContext.getString(R.string.format_course), heading));
                }

                @Override
                public void onSimulationStopped() {
                    statusText.setText(R.string.status_stopped);
                    statusText.setTextColor(COLOR_UNSELECTED);
                }
            });

            controller.start();

            // Update UI
            startStopBtn.setText(R.string.btn_stop);
            statusText.setText(String.format(Locale.US,
                    pluginContext.getString(R.string.status_running), selectedMode.name()));
            statusText.setTextColor(COLOR_SELECTED);

            setInputsEnabled(false, callsignInput, latInput, lonInput, gpsBtn, mapCenterBtn,
                    continueCheck, speedInput, intervalInput, radiusInput, squareInput,
                    lineInput, lineBtn, circleBtn, squareBtn);

        } catch (NumberFormatException e) {
            toast(R.string.error_invalid_number);
        }
    }

    private void setInputsEnabled(boolean enabled, View... views) {
        for (View v : views) {
            if (v != null) {
                v.setEnabled(enabled);
                v.setAlpha(enabled ? 1.0f : 0.5f);
            }
        }
    }

    private void toast(int resId) {
        Toast.makeText(pluginContext, resId, Toast.LENGTH_SHORT).show();
    }
}