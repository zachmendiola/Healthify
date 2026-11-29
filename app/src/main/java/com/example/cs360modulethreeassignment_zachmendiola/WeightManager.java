package com.example.cs360modulethreeassignment_zachmendiola;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.util.Patterns;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Application logic layer.
// The activities only handle the screen, this class handles validation and talks to DatabaseHelper.
public class WeightManager {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US);

    private DatabaseHelper db;
    private SharedPreferences prefs;

    public WeightManager(Context context) {
        db = new DatabaseHelper(context);
        prefs = context.getSharedPreferences("healthify_prefs", Context.MODE_PRIVATE);
    }

    // ---------- Validation (returns an error message, or null if the input is ok) ----------

    public String validateLogin(String email, String password) {
        if (email.isEmpty() || password.isEmpty()) {
            return "Email and password are required";
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return "Please enter a valid email address";
        }
        return null;
    }

    public String validateRegistration(String email, String password) {
        String error = validateLogin(email, password);
        if (error != null) {
            return error;
        }
        if (password.length() < 8) {
            return "Password must be at least 8 characters";
        }
        return null;
    }

    public String validateEntry(String weight, String date) {
        if (weight.isEmpty() || date.isEmpty()) {
            return "Weight and date are required";
        }

        double value;
        try {
            value = Double.parseDouble(weight);
        } catch (NumberFormatException e) {
            return "Weight must be a number";
        }
        if (value <= 0 || value > 1000) {
            return "Weight must be between 1 and 1000 lbs";
        }

        SimpleDateFormat format = new SimpleDateFormat("MM/dd/yyyy", Locale.US);
        format.setLenient(false);
        try {
            if (!date.matches("\\d{2}/\\d{2}/\\d{4}")) {
                throw new ParseException(date, 0);
            }
            format.parse(date);
        } catch (ParseException e) {
            return "Date must be a real date in MM/DD/YYYY format";
        }
        return null;
    }

    // ---------- Users ----------

    public boolean login(String email, String password) {
        return db.checkUser(email, password);
    }

    public boolean userExists(String email) {
        return db.userExists(email);
    }

    public boolean register(String email, String password) {
        return db.registerUser(email, password);
    }

    // ---------- Weight entries ----------

    // Get user id
    public long getUserId(String email) {
        return db.getUserId(email);
    }

    // Converts a date string to ISO
    private String toIso(String date) {
        return LocalDate.parse(date, DATE_FORMAT).toString();
    }

    // Add a weight entry for a user
    public boolean addWeight(long userId, String weight, String date) {
        return db.insertEvent(userId, Double.parseDouble(weight), toIso(date));
    }

    // Update a weight entry for a user
    public boolean updateWeight(long userId, int id, String weight, String date) {
        return db.updateEvent(userId, id, Double.parseDouble(weight), toIso(date));
    }

    // Delete a weight entry for a user
    public boolean deleteWeight(long userId, int id) {
        return db.deleteEvent(userId, id);
    }

    // Get all weight entries for a user, ordering by date
    public Cursor getWeights(long userId) {
        return db.getAllEvents(userId);
    }

    // Get all weight entries for a user between two dates, ordering by date
    public List<WeightEntry> getEntriesBetween(long userId, LocalDate from, LocalDate to) {
        return toEntries(db.getEventsBetween(userId, from.toString(), to.toString()));
    }

    // Get stats for a user
    private List<WeightEntry> getEntries(long userId) {
        return toEntries(db.getAllEvents(userId));
    }

    // Convert cursor to a collection of WeightEntries
    private List<WeightEntry> toEntries(Cursor cursor) {
        List<WeightEntry> entries = new ArrayList<>();
        while (cursor.moveToNext()) {
            try {
                double weight = Double.parseDouble(cursor.getString(1));
                LocalDate date = LocalDate.parse(cursor.getString(2), DATE_FORMAT);
                entries.add(new WeightEntry(weight, date));
            } catch (RuntimeException e) {
                // invalid rows passthru
            }
        }
        cursor.close();
        return entries;
    }

    // Goal weight setter
    public void setGoalWeight(double goal) {
        prefs.edit().putFloat("goal_weight", (float) goal).apply();
    }

    // Progress summary getter, string builder for the progress

    public String getProgressSummary(long userId) {
        WeightStats stats = new WeightStats(getEntries(userId));
        if (stats.isEmpty()) {
            return "No weight entries yet. Add one above to start tracking!";
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "Start: %.1f lbs   Current: %.1f lbs   Change: %+.1f lbs\n",
                stats.start().weight, stats.current().weight, stats.totalChange()));

        if (prefs.contains("goal_weight")) {
            double goal = prefs.getFloat("goal_weight", 0f);
            sb.append(String.format(Locale.US, "Goal: %.1f lbs (%.0f%% there)\n", goal, stats.percentToGoal(goal)));
        }

        // Highest + lowest, last 30 days
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(30);
        double[] range = db.getStatsBetween(userId, from.toString(), to.toString());
        if (range[0] > 0) {
            sb.append(String.format(Locale.US, "Last 30 days: avg %.1f lbs, high %.1f lbs, low %.1f lbs (%d entries)\n",
                    range[1], range[3], range[2], (long) range[0]));
        }

        // Weekly avg
        sb.append("Weekly averages:\n");
        for (Map.Entry<LocalDate, Double> week : stats.weeklyAverages().entrySet()) {
            sb.append(String.format(Locale.US, "  Week of %s: %.1f lbs\n", week.getKey().format(DATE_FORMAT), week.getValue()));
        }

        // Monthly avg
        sb.append("Monthly averages:\n");
        for (Map.Entry<YearMonth, Double> month : stats.monthlyAverages().entrySet()) {
            sb.append(String.format(Locale.US, "  %s: %.1f lbs\n", month.getKey(), month.getValue()));
        }
        return sb.toString().trim();
    }
}
