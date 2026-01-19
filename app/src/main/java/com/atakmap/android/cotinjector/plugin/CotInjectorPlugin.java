package com.atakmap.android.cotinjector.plugin;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.atak.plugins.impl.PluginContextProvider;
import com.atak.plugins.impl.PluginLayoutInflater;
import com.atakmap.android.cotinjector.CotInjector;
import com.atakmap.android.maps.MapView;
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
 * This plugin can be used to generate random CoT tracks in a region of interest for performance testing
 * and includes GPS Tracker Simulation with Circle, Line, and Square patterns
 */
public class CotInjectorPlugin implements IPlugin {

    private final double LAT1 = 30;
    private final double LON1 = 50;
    private final double LAT2 = 40;
    private final double LON2 = 60;
    private final int COUNT = 1500;
    private final int INTERVAL = 0;
    private final int THREADS = 1;
    private final boolean UPDATES = false;

    IServiceController serviceController;
    Context pluginContext;
    IHostUIService uiService;
    ToolbarItem toolbarItem;
    Pane templatePane;
    Pane gpsSimPane;
    CotInjector cotInjector = new CotInjector(LAT1, LON1, LAT2, LON2, COUNT, INTERVAL, THREADS, UPDATES);

    // GPS Simulation controller
    private GpsSimController gpsSimController;

    public CotInjectorPlugin(IServiceController serviceController) {
        this.serviceController = serviceController;
        final PluginContextProvider ctxProvider = serviceController
                .getService(PluginContextProvider.class);
        if (ctxProvider != null) {
            pluginContext = ctxProvider.getPluginContext();
            pluginContext.setTheme(R.style.ATAKPluginTheme);
        }

        // obtain the UI service
        uiService = serviceController.getService(IHostUIService.class);

        // initialize the toolbar button for the plugin
        toolbarItem = new ToolbarItem.Builder(
                pluginContext.getString(R.string.app_name),
                MarshalManager.marshal(
                        pluginContext.getResources().getDrawable(R.drawable.ic_launcher),
                        android.graphics.drawable.Drawable.class,
                        gov.tak.api.commons.graphics.Bitmap.class))
                .setListener(new ToolbarItemAdapter() {
                    @Override
                    public void onClick(ToolbarItem item) {
                        showPane();
                    }
                })
                .build();
    }

    @Override
    public void onStart() {
        // the plugin is starting, add the button to the toolbar
        if (uiService == null)
            return;

        uiService.addToolbarItem(toolbarItem);
    }

    @Override
    public void onStop() {
        // the plugin is stopping, remove the button from the toolbar
        if (uiService == null)
            return;

        uiService.removeToolbarItem(toolbarItem);

        // Cleanup GPS simulation
        if (gpsSimController != null) {
            gpsSimController.shutdown();
            gpsSimController = null;
        }
    }

    private void showPane() {
        // instantiate the plugin view if necessary
        if(templatePane == null) {
            templatePane = new PaneBuilder(PluginLayoutInflater.inflate(pluginContext,
                    R.layout.main_layout, null))
                    .setMetaValue(Pane.RELATIVE_LOCATION, Pane.Location.Default)
                    .setMetaValue(Pane.PREFERRED_WIDTH_RATIO, 0.5D)
                    .setMetaValue(Pane.PREFERRED_HEIGHT_RATIO, 0.5D)
                    .build();
        }

        // if the plugin pane is not visible, show it!
        if(!uiService.isPaneVisible(templatePane)) {
            uiService.showPane(templatePane, null);
        }

        View mainView = MarshalManager.marshal(templatePane, Pane.class, View.class);
        final EditText lat1Entry = mainView.findViewById(R.id.lat1Entry);
        final EditText lon1Entry = mainView.findViewById(R.id.lon1Entry);
        final EditText lat2Entry = mainView.findViewById(R.id.lat2Entry);
        final EditText lon2Entry = mainView.findViewById(R.id.lon2Entry);
        final EditText countEntry = mainView.findViewById(R.id.countEntry);
        final EditText intervalEntry = mainView.findViewById(R.id.intervalEntry);
        final EditText threadsEntry = mainView.findViewById(R.id.threadsEntry);
        final Button controlButton = mainView.findViewById(R.id.controlButton);
        final Button resetButton = mainView.findViewById(R.id.resetButton);
        final Button gpsSimButton = mainView.findViewById(R.id.gpsSimButton);
        final CheckBox updatesCheck = mainView.findViewById(R.id.updateCheck);

        Runnable resetAction = new Runnable() {
            @Override
            public void run() {
                lat1Entry.setText(Double.toString(LAT1));
                lat2Entry.setText(Double.toString(LAT2));
                lon1Entry.setText(Double.toString(LON1));
                lon2Entry.setText(Double.toString(LON2));
                countEntry.setText(Integer.toString(COUNT));
                intervalEntry.setText(Integer.toString(INTERVAL));
                threadsEntry.setText(Integer.toString(THREADS));
                updatesCheck.setChecked(UPDATES);
            }
        };

        resetAction.run();

        controlButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Button button = (Button) view;
                if (button.getText().equals(pluginContext.getString(R.string.start))) {
                    try {
                        final int count = Integer.parseInt(String.valueOf(countEntry.getEditableText()));
                        final int interval = Integer.parseInt(String.valueOf(intervalEntry.getEditableText()));
                        final double lat1 = Double.parseDouble(String.valueOf(lat1Entry.getEditableText()));
                        final double lon1 = Double.parseDouble(String.valueOf(lon1Entry.getEditableText()));
                        final double lat2 = Double.parseDouble(String.valueOf(lat2Entry.getEditableText()));
                        final double lon2 = Double.parseDouble(String.valueOf(lon2Entry.getEditableText()));
                        final int threads = Integer.parseInt(String.valueOf(threadsEntry.getEditableText()));
                        final boolean updates = updatesCheck.isChecked();
                        if (threads < 1)
                            throw new IllegalStateException("threads must be >= 1");
                        lat1Entry.setEnabled(false);
                        lon1Entry.setEnabled(false);
                        lat2Entry.setEnabled(false);
                        lon2Entry.setEnabled(false);
                        countEntry.setEnabled(false);
                        intervalEntry.setEnabled(false);
                        threadsEntry.setEnabled(false);
                        resetButton.setEnabled(false);
                        updatesCheck.setEnabled(false);
                        button.setText(pluginContext.getString(R.string.stop));
                        cotInjector.setBounds(lat1, lon1, lat2, lon2);
                        cotInjector.setCount(count);
                        cotInjector.setInterval(interval);
                        cotInjector.setThreads(threads);
                        cotInjector.setUpdates(updates);
                        cotInjector.start();
                    } catch (Exception ex) {
                        Toast.makeText(pluginContext, "Invalid entry(s)", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    button.setText(pluginContext.getString(R.string.start));
                    cotInjector.stop();
                    lat1Entry.setEnabled(true);
                    lon1Entry.setEnabled(true);
                    lat2Entry.setEnabled(true);
                    lon2Entry.setEnabled(true);
                    countEntry.setEnabled(true);
                    countEntry.setText(Integer.toString(cotInjector.getCount()));
                    intervalEntry.setEnabled(true);
                    threadsEntry.setEnabled(true);
                    resetButton.setEnabled(true);
                    updatesCheck.setEnabled(true);
                }
            }
        });

        resetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                resetAction.run();
            }
        });

        // GPS Simulation button handler
        if (gpsSimButton != null) {
            gpsSimButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    showGpsSimPane();
                }
            });
        }
    }

    private void showGpsSimPane() {
        // Create GPS simulation pane if necessary
        if (gpsSimPane == null) {
            gpsSimPane = new PaneBuilder(PluginLayoutInflater.inflate(pluginContext,
                    R.layout.gps_sim_layout, null))
                    .setMetaValue(Pane.RELATIVE_LOCATION, Pane.Location.Default)
                    .setMetaValue(Pane.PREFERRED_WIDTH_RATIO, 0.5D)
                    .setMetaValue(Pane.PREFERRED_HEIGHT_RATIO, 0.7D)
                    .build();
        }

        // Show the GPS simulation pane
        if (!uiService.isPaneVisible(gpsSimPane)) {
            uiService.showPane(gpsSimPane, null);
        }

        View gpsView = MarshalManager.marshal(gpsSimPane, Pane.class, View.class);

        // Get MapView for path tracing
        final MapView mapView = MapView.getMapView();

        final EditText callsignEntry = gpsView.findViewById(R.id.callsignEntry);
        final EditText startLatEntry = gpsView.findViewById(R.id.startLatEntry);
        final EditText startLonEntry = gpsView.findViewById(R.id.startLonEntry);
        final Button useCurrentPosBtn = gpsView.findViewById(R.id.useCurrentPosBtn);
        final EditText intervalEntry = gpsView.findViewById(R.id.intervalEntry);
        final EditText speedEntry = gpsView.findViewById(R.id.speedEntry);
        final EditText radiusEntry = gpsView.findViewById(R.id.radiusEntry);
        final EditText squareSideEntry = gpsView.findViewById(R.id.squareSideEntry);
        final Button lineModeBtn = gpsView.findViewById(R.id.lineModeBtn);
        final Button circleModeBtn = gpsView.findViewById(R.id.circleModeBtn);
        final Button squareModeBtn = gpsView.findViewById(R.id.squareModeBtn);
        final Button clearTraceBtn = gpsView.findViewById(R.id.clearTraceBtn);
        final Button startStopBtn = gpsView.findViewById(R.id.startStopBtn);
        final TextView statusText = gpsView.findViewById(R.id.statusText);
        final TextView positionText = gpsView.findViewById(R.id.positionText);
        final TextView velocityText = gpsView.findViewById(R.id.velocityText);
        final TextView courseText = gpsView.findViewById(R.id.courseText);

        final GpsSimController.PathMode[] currentMode = {GpsSimController.PathMode.CIRCLE};

        // Helper method to update mode button appearances
        final Runnable updateModeButtons = new Runnable() {
            @Override
            public void run() {
                switch (currentMode[0]) {
                    case LINE:
                        lineModeBtn.setText("Line ✓\n(Blue)");
                        circleModeBtn.setText("Circle\n(Green)");
                        squareModeBtn.setText("Square\n(Red)");
                        break;
                    case CIRCLE:
                        lineModeBtn.setText("Line\n(Blue)");
                        circleModeBtn.setText("Circle ✓\n(Green)");
                        squareModeBtn.setText("Square\n(Red)");
                        break;
                    case SQUARE:
                        lineModeBtn.setText("Line\n(Blue)");
                        circleModeBtn.setText("Circle\n(Green)");
                        squareModeBtn.setText("Square ✓\n(Red)");
                        break;
                }
            }
        };

        // Initialize button state
        updateModeButtons.run();

        // Use current map center button
        useCurrentPosBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mapView != null) {
                    GeoPoint center = mapView.getPoint().get();
                    startLatEntry.setText(String.format(Locale.US, "%.6f", center.getLatitude()));
                    startLonEntry.setText(String.format(Locale.US, "%.6f", center.getLongitude()));
                    Toast.makeText(pluginContext, "Using map center position", Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Mode button handlers
        lineModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMode[0] = GpsSimController.PathMode.LINE;
                updateModeButtons.run();
                Toast.makeText(pluginContext, "Mode: LINE (Blue trace)", Toast.LENGTH_SHORT).show();
            }
        });

        circleModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMode[0] = GpsSimController.PathMode.CIRCLE;
                updateModeButtons.run();
                Toast.makeText(pluginContext, "Mode: CIRCLE (Green trace)", Toast.LENGTH_SHORT).show();
            }
        });

        squareModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMode[0] = GpsSimController.PathMode.SQUARE;
                updateModeButtons.run();
                Toast.makeText(pluginContext, "Mode: SQUARE (Red trace)", Toast.LENGTH_SHORT).show();
            }
        });

        // Clear trace button handler
        if (clearTraceBtn != null) {
            clearTraceBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (gpsSimController != null) {
                        gpsSimController.clearAllTraces();
                        Toast.makeText(pluginContext, "All traces cleared", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(pluginContext, "No traces to clear", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        // Start/Stop button handler
        startStopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    // If running, stop
                    if (gpsSimController != null && gpsSimController.isRunning()) {
                        gpsSimController.stop();
                        startStopBtn.setText("Start");
                        statusText.setText("Status: stopped");
                        statusText.setTextColor(0xFF888888);

                        // Re-enable inputs
                        callsignEntry.setEnabled(true);
                        startLatEntry.setEnabled(true);
                        startLonEntry.setEnabled(true);
                        useCurrentPosBtn.setEnabled(true);
                        intervalEntry.setEnabled(true);
                        speedEntry.setEnabled(true);
                        radiusEntry.setEnabled(true);
                        squareSideEntry.setEnabled(true);
                        lineModeBtn.setEnabled(true);
                        circleModeBtn.setEnabled(true);
                        squareModeBtn.setEnabled(true);
                        return;
                    }

                    // Parse settings
                    String callsign = callsignEntry.getText().toString().trim();
                    if (callsign.isEmpty()) callsign = "SIM-1";

                    double startLat = Double.parseDouble(startLatEntry.getText().toString().trim());
                    double startLon = Double.parseDouble(startLonEntry.getText().toString().trim());
                    long intervalMs = Long.parseLong(intervalEntry.getText().toString().trim());
                    double speedMps = Double.parseDouble(speedEntry.getText().toString().trim());

                    // Parse radius and square side length
                    double radius = Double.parseDouble(radiusEntry.getText().toString().trim());
                    double squareSide = Double.parseDouble(squareSideEntry.getText().toString().trim());

                    // Validate
                    if (intervalMs < 200) {
                        Toast.makeText(pluginContext, "Interval must be at least 200ms", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (speedMps < 0.5 || speedMps > 100) {
                        Toast.makeText(pluginContext, "Speed must be between 0.5 and 100 m/s", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (radius < 10 || radius > 10000) {
                        Toast.makeText(pluginContext, "Radius must be between 10 and 10000 meters", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (squareSide < 10 || squareSide > 10000) {
                        Toast.makeText(pluginContext, "Square side must be between 10 and 10000 meters", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Create controller if needed
                    if (gpsSimController == null) {
                        gpsSimController = new GpsSimController();
                    }

                    // Set MapView for path tracing
                    gpsSimController.setMapView(mapView);

                    // Set start position
                    gpsSimController.setStartPosition(startLat, startLon);

                    // Set size parameters
                    gpsSimController.setCircleRadius(radius);
                    gpsSimController.setSquareSideLength(squareSide);

                    // Set up position listener
                    gpsSimController.setPositionListener(new GpsSimController.PositionListener() {
                        @Override
                        public void onPositionUpdate(double lat, double lon, double speed, double course) {
                            positionText.setText(String.format(Locale.US, "Position: %.6f, %.6f", lat, lon));
                            velocityText.setText(String.format(Locale.US, "Velocity: %.2f m/s", speed));
                            courseText.setText(String.format(Locale.US, "Course: %.1f°", course));
                        }

                        @Override
                        public void onStatusChange(boolean running, String message) {
                            statusText.setText("Status: " + message);
                            if (running) {
                                statusText.setTextColor(0xFF4CAF50); // Green
                            } else {
                                statusText.setTextColor(0xFF888888); // Gray
                            }
                        }
                    });

                    // Configure and start
                    gpsSimController.configure(callsign, intervalMs, speedMps, currentMode[0]);
                    gpsSimController.start();

                    startStopBtn.setText("Stop");
                    statusText.setText("Status: running (" + currentMode[0] + ")");
                    statusText.setTextColor(0xFF4CAF50);

                    // Disable inputs while running
                    callsignEntry.setEnabled(false);
                    startLatEntry.setEnabled(false);
                    startLonEntry.setEnabled(false);
                    useCurrentPosBtn.setEnabled(false);
                    intervalEntry.setEnabled(false);
                    speedEntry.setEnabled(false);
                    radiusEntry.setEnabled(false);
                    squareSideEntry.setEnabled(false);
                    lineModeBtn.setEnabled(false);
                    circleModeBtn.setEnabled(false);
                    squareModeBtn.setEnabled(false);

                } catch (NumberFormatException e) {
                    Toast.makeText(pluginContext, "Invalid number format", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(pluginContext, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}