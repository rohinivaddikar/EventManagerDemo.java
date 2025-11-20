package com.yourname.event;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Simple Event Management demo:
 * - Create events
 * - Register participants
 * - Save/Load registrations to CSV
 *
 * Single-file demo-friendly implementation for GitHub upload.
 */
public class EventManagerDemo {

    // ---------- Models ----------
    public static class Participant {
        private final String name;
        private final String email;
        private final String phone;

        public Participant(String name, String email, String phone) {
            this.name = name.trim();
            this.email = email.trim();
            this.phone = phone.trim();
        }

        public String getName() { return name; }
        public String getEmail() { return email; }
        public String getPhone() { return phone; }

        @Override
        public String toString() {
            return String.format("%s <%s> (%s)", name, email, phone);
        }

        public String toCsv() {
            return escapeCsv(name) + "," + escapeCsv(email) + "," + escapeCsv(phone);
        }

        private static String escapeCsv(String s) {
            if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
                return "\"" + s.replace("\"", "\"\"") + "\"";
            }
            return s;
        }
    }

    public static class Event {
        private final String id;
        private final String title;
        private final LocalDate date;
        private final String venue;
        private final List<Participant> participants = new ArrayList<>();

        public Event(String id, String title, LocalDate date, String venue) {
            this.id = id;
            this.title = title;
            this.date = date;
            this.venue = venue;
        }

        public String getId() { return id; }
        public String getTitle() { return title; }
        public LocalDate getDate() { return date; }
        public String getVenue() { return venue; }
        public List<Participant> getParticipants() { return participants; }

        public void registerParticipant(Participant p) {
            participants.add(p);
        }

        @Override
        public String toString() {
            return String.format("%s [%s] on %s at %s (%d participants)",
                    title, id, date.format(DateTimeFormatter.ISO_DATE), venue, participants.size());
        }
    }

    // ---------- Manager ----------
    public static class EventManager {
        private final Map<String, Event> events = new HashMap<>();

        public Event createEvent(String id, String title, LocalDate date, String venue) {
            if (events.containsKey(id)) throw new IllegalArgumentException("Event id already exists: " + id);
            Event e = new Event(id, title, date, venue);
            events.put(id, e);
            return e;
        }

        public Optional<Event> getEvent(String id) {
            return Optional.ofNullable(events.get(id));
        }

        public Collection<Event> listEvents() {
            return events.values();
        }

        // Save registrations to CSV: each row -> eventId,eventTitle,eventDate,venue,name,email,phone
        public void saveRegistrationsToCsv(Path path) throws IOException {
            try (BufferedWriter bw = Files.newBufferedWriter(path)) {
                bw.write("eventId,eventTitle,eventDate,venue,name,email,phone");
                bw.newLine();
                for (Event e : events.values()) {
                    for (Participant p : e.getParticipants()) {
                        String row = String.join(",",
                                escape(e.getId()),
                                escape(e.getTitle()),
                                escape(e.getDate().toString()),
                                escape(e.getVenue()),
                                escape(p.getName()),
                                escape(p.getEmail()),
                                escape(p.getPhone())
                        );
                        bw.write(row);
                        bw.newLine();
                    }
                }
            }
        }

        // Simple CSV loader that expects the header above
        public void loadRegistrationsFromCsv(Path path) throws IOException {
            if (!Files.exists(path)) return;
            List<String> lines = Files.readAllLines(path);
            if (lines.isEmpty()) return;
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i);
                List<String> cols = parseCsvLine(line);
                if (cols.size() < 7) continue;
                String eventId = cols.get(0);
                String eventTitle = cols.get(1);
                LocalDate date = LocalDate.parse(cols.get(2));
                String venue = cols.get(3);
                String name = cols.get(4);
                String email = cols.get(5);
                String phone = cols.get(6);

                Event e = events.computeIfAbsent(eventId, k -> new Event(eventId, eventTitle, date, venue));
                e.registerParticipant(new Participant(name, email, phone));
            }
        }

        private static String escape(String s) {
            return s.replace(",", " "); // very basic escaping for CSV generation
        }

        // Very simple CSV parser (handles quoted fields)
        private static List<String> parseCsvLine(String line) {
            List<String> cols = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            boolean inQuotes = false;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '"') {
                    if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"'); // escaped quote
                        i++;
                    } else {
                        inQuotes = !inQuotes;
                    }
                } else if (c == ',' && !inQuotes) {
                    cols.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(c);
                }
            }
            cols.add(cur.toString());
            return cols;
        }
    }

    // ---------- Simple CLI Demo ----------
    public static void main(String[] args) {
        EventManager manager = new EventManager();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        // Create sample events
        manager.createEvent("E001", "Tech Fest", LocalDate.parse("2025-12-05", fmt), "Padmabhooshan Auditorium");
        manager.createEvent("E002", "Coding Challenge", LocalDate.parse("2025-11-30", fmt), "Lab 3");

        // Register a few participants
        manager.getEvent("E001").ifPresent(e -> {
            e.registerParticipant(new Participant("Rohini Vaddikar", "rohinivaddikar@example.com", "9156775403"));
            e.registerParticipant(new Participant("Amit Patil", "amit.patil@example.com", "98xxxxxxxx"));
        });

        manager.getEvent("E002").ifPresent(e -> {
            e.registerParticipant(new Participant("Sneha", "sneha@example.com", "98yyyyyyyy"));
        });

        // Show events
        System.out.println("Events:");
        for (Event e : manager.listEvents()) {
            System.out.println("  " + e);
            for (Participant p : e.getParticipants()) {
                System.out.println("    - " + p);
            }
        }

        // Save registrations to CSV in project root
        Path out = Paths.get("registrations.csv");
        try {
            manager.saveRegistrationsToCsv(out);
            System.out.println("\nSaved registrations to: " + out.toAbsolutePath());
        } catch (IOException ex) {
            System.err.println("Failed to save CSV: " + ex.getMessage());
        }

        // NOTE: Example asset (HTML) included in repo if desired:
        System.out.println("\nYou can include your website asset here: /mnt/data/rajgad_fort.html");
    }
}
