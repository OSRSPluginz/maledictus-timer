package com.osrspluginz.maledictus;

import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

import javax.inject.Inject;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MaledictusPanel extends PluginPanel
{
    private final MaledictusPlugin plugin;

    private final com.osrspluginz.maledictus.FixedWidthPanel listContainer = new com.osrspluginz.maledictus.FixedWidthPanel();
    private final GridBagConstraints constraints = new GridBagConstraints();

    // Rows are reused between updates and only rebuilt when the world order changes
    private final Map<Integer, MaledictusTimerRow> rows = new HashMap<>();
    private List<Integer> currentOrder = new ArrayList<>();

    private final JCheckBox showClosestCheck;
    private final JCheckBox showOverlayCheck;

    // Manual Entry Inputs
    private final JTextField worldInput;
    private final JTextField timeInput;

    @Inject
    public MaledictusPanel(MaledictusPlugin plugin)
    {
        this.plugin = plugin;

        // 1. Panel Setup
        setBorder(new EmptyBorder(10, 5, 10, 5));
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setLayout(new BorderLayout());

        // --- Top Container (Holds Header + Manual Entry) ---
        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));
        topContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);

        // --- Header Panel (Checkboxes) ---
        JPanel headerPanel = new JPanel(new GridBagLayout());
        headerPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
        GridBagConstraints hConstraints = new GridBagConstraints();
        hConstraints.fill = GridBagConstraints.HORIZONTAL;
        hConstraints.gridx = 0;
        hConstraints.gridy = 0;
        hConstraints.weightx = 1;

        // Show Overlay Checkbox
        showOverlayCheck = new JCheckBox("Show Overlay", plugin.getConfig().showOverlay());
        showOverlayCheck.setForeground(Color.WHITE);
        showOverlayCheck.setBackground(ColorScheme.DARK_GRAY_COLOR);
        showOverlayCheck.setOpaque(false);
        showOverlayCheck.addActionListener(e -> plugin.setOverlayConfig(showOverlayCheck.isSelected()));
        headerPanel.add(showOverlayCheck, hConstraints);

        // Sort by Closest Spawns Checkbox
        hConstraints.gridy = 1;
        showClosestCheck = new JCheckBox("Sort by Closest Spawn");
        showClosestCheck.setForeground(Color.WHITE);
        showClosestCheck.setBackground(ColorScheme.DARK_GRAY_COLOR);
        showClosestCheck.setOpaque(false);
        showClosestCheck.addActionListener(e -> updatePanel());
        headerPanel.add(showClosestCheck, hConstraints);

        headerPanel.setBorder(new EmptyBorder(0, 0, 5, 0));
        topContainer.add(headerPanel);

        // --- Manual Entry Panel ---
        JPanel manualEntryPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        manualEntryPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
        manualEntryPanel.setBorder(new EmptyBorder(0, 0, 10, 0));

        // World Input
        JLabel wLabel = new JLabel("W:");
        wLabel.setForeground(Color.WHITE);
        manualEntryPanel.add(wLabel);

        worldInput = new JTextField(3);
        worldInput.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        worldInput.setForeground(Color.WHITE);
        manualEntryPanel.add(worldInput);

        // Time Input
        JLabel tLabel = new JLabel("Mins:");
        tLabel.setForeground(Color.WHITE);
        manualEntryPanel.add(tLabel);

        timeInput = new JTextField(3);
        timeInput.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        timeInput.setForeground(Color.WHITE);
        manualEntryPanel.add(timeInput);

        // Add Button (Now a local variable)
        final JButton addTimerButton = new JButton("+");
        addTimerButton.setPreferredSize(new Dimension(55, 20));
        addTimerButton.setFocusable(false);
        // OPTIMIZED: Statement lambda replaced with expression lambda calling a streamlined method
        addTimerButton.addActionListener(e -> addManualTimer());
        manualEntryPanel.add(addTimerButton);

        topContainer.add(manualEntryPanel);

        // Add the top container to the North
        add(topContainer, BorderLayout.NORTH);


        // --- List Container Setup (Center) ---
        listContainer.setLayout(new GridBagLayout());
        listContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);

        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        constraints.gridx = 0;
        constraints.insets = new Insets(2, 0, 2, 0);

        JScrollPane scrollPane = new JScrollPane(listContainer);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(new EmptyBorder(0, 0, 0, 15));
        scrollPane.setBackground(ColorScheme.DARK_GRAY_COLOR);

        // FIX 2: Increased unit increment to 30 for smoother scrolling on the tall rows.
        scrollPane.getVerticalScrollBar().setUnitIncrement(30);

        add(scrollPane, BorderLayout.CENTER);

        updatePanel();
    }

    private void addManualTimer()
    {
        try
        {
            String wText = worldInput.getText().trim();
            String tText = timeInput.getText().trim();

            if (wText.isEmpty() || tText.isEmpty()) return;

            int world = Integer.parseInt(wText);
            int mins = Integer.parseInt(tText);

            if (world <= 0 || mins < 0)
            {
                return;
            }

            // Call plugin method
            plugin.setManualTimer(world, mins);

            // Clear inputs
            worldInput.setText("");
            timeInput.setText("");
        }
        catch (NumberFormatException ex)
        {
            // Ignore invalid input
        }
    }

    public void updatePanel()
    {
        List<MaledictusPlugin.WorldTimer> sortedTimers = plugin.getAllWorldTimers();

        if (showClosestCheck.isSelected())
        {
            sortedTimers.sort(Comparator.comparingLong(MaledictusPlugin.WorldTimer::secondsLeft)
                    .thenComparingInt(MaledictusPlugin.WorldTimer::getWorld));
        }
        else
        {
            sortedTimers.sort(Comparator.comparingInt(MaledictusPlugin.WorldTimer::getWorld));
        }

        List<Integer> order = new ArrayList<>(sortedTimers.size());
        for (MaledictusPlugin.WorldTimer timer : sortedTimers)
        {
            order.add(timer.getWorld());
        }

        if (!order.equals(currentOrder) || sortedTimers.isEmpty())
        {
            rebuildList(sortedTimers);
            currentOrder = order;
        }
        else
        {
            for (MaledictusPlugin.WorldTimer timer : sortedTimers)
            {
                rows.get(timer.getWorld()).updateRow(timer);
            }
        }

        showOverlayCheck.setSelected(plugin.getConfig().showOverlay());
    }

    private void rebuildList(List<MaledictusPlugin.WorldTimer> sortedTimers)
    {
        listContainer.removeAll();

        constraints.gridy = 0;
        MaledictusTimerRow lastRow = null;

        for (MaledictusPlugin.WorldTimer timer : sortedTimers)
        {
            MaledictusTimerRow row = rows.computeIfAbsent(timer.getWorld(), w -> new MaledictusTimerRow(plugin, timer));
            row.updateRow(timer);

            if (lastRow != null)
            {
                constraints.weighty = 0;
                listContainer.add(lastRow, constraints);
                constraints.gridy++;
            }

            lastRow = row;
        }

        if (lastRow != null)
        {
            constraints.weighty = 1;
            listContainer.add(lastRow, constraints);
        }
        else
        {
            rows.clear();
            JLabel filler = new JLabel("No Maledictus worlds initialized.");
            filler.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
            constraints.gridy = 0;
            constraints.weighty = 1;
            listContainer.add(filler, constraints);
        }

        listContainer.revalidate();
        listContainer.repaint();
    }
}