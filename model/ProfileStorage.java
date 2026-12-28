package model;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;

public class ProfileStorage {

    private static final Path FILE = Paths.get(System.getProperty("user.home"), "geri-donusum-profiles.txt");

    public ProfileStorage() {
    }

    public void save(ArrayList<UserProfile> profiles) {
        if (profiles == null) {
            return;
        }
        try (BufferedWriter w = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
            for (UserProfile p : profiles) {
                w.write(p.getUsername() + "|" + p.getTotalScore() + "|" + p.getPlasticCount() + "|"
                        + p.getGlassCount() + "|" + p.getPaperCount() + "|" + p.getOrganicCount() + "|"
                        + p.getHighestPark() + "|" + p.getBestScore() + "|" + p.getSkills());
                w.newLine();
            }
        } catch (IOException e) {
            System.err.println("Profiller kaydedilemedi: " + e.getMessage());
        }
    }

    public ArrayList<UserProfile> load() {
        ArrayList<UserProfile> list = new ArrayList<>();
        if (!Files.exists(FILE)) {
            return list;
        }
        try (BufferedReader r = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|");
                if (parts.length < 7 || parts.length > 9) {
                    continue;
                }
                try {
                    String name = parts[0].trim();
                    if (name.isEmpty() || contains(list, name)) {
                        continue;
                    }
                    int total = Integer.parseInt(parts[1].trim());
                    int plastic = Integer.parseInt(parts[2].trim());
                    int glass = Integer.parseInt(parts[3].trim());
                    int paper = Integer.parseInt(parts[4].trim());
                    int organic = Integer.parseInt(parts[5].trim());
                    int highest = Integer.parseInt(parts[6].trim());
                    int best = 0;
                    String skills = "0000000";
                    if (parts.length >= 8) {
                        best = Integer.parseInt(parts[7].trim());
                    }
                    if (parts.length == 9) {
                        skills = parts[8].trim();
                    }
                    list.add(new UserProfile(name, total, plastic, glass, paper, organic, highest, best, skills));
                } catch (NumberFormatException e) {
                    System.err.println("Bozuk satır atlandı: " + line);
                }
            }
        } catch (IOException e) {
            System.err.println("Profiller okunamadı: " + e.getMessage());
        }
        return list;
    }

    private boolean contains(ArrayList<UserProfile> list, String name) {
        for (UserProfile p : list) {
            if (p.getUsername().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }
}
