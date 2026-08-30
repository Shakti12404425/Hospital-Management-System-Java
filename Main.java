import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Scanner;
import java.util.TreeMap;

public class Main {

    private static final String RESET  = "\u001B[0m";
    private static final String BOLD   = "\u001B[1m";
    private static final String CYAN   = "\u001B[36m";
    private static final String GREEN  = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String RED    = "\u001B[31m";
    private static final String BLUE   = "\u001B[34m";

    private static final Scanner sc = new Scanner(System.in);

    private static int patientCounter     = 1;
    private static int doctorCounter      = 1;
    private static int appointmentCounter = 1;

    private static String nextPid() { return "p" + patientCounter++;     }
    private static String nextDid() { return "d" + doctorCounter++;      }
    private static String nextAid() { return "a" + appointmentCounter++; }

    static class Patient implements Comparable<Patient> {
        final String id;
        String name, disease;
        int age, severity;

        Patient(String id, String name, int age, String disease, int severity) {
            this.id = id; this.name = name; this.age = age;
            this.disease = disease; this.severity = severity;
        }

        @Override public int compareTo(Patient o) {
            return Integer.compare(this.severity, o.severity);
        }

        @Override public String toString() {
            return String.format("%-6s %-22s %-18s %3d  %s",
                    id, name, disease, age, severityLabel(severity));
        }
    }

    static class Doctor {
        final String id;
        String name, specialization, password;
        boolean available;

        Doctor(String id, String name, String specialization,
               String password, boolean available) {
            this.id = id; this.name = name;
            this.specialization = specialization;
            this.password = password;
            this.available = available;
        }

        @Override public String toString() {
            return String.format("%-6s %-22s %-18s %s",
                    id, name, specialization,
                    available ? GREEN + "Available" + RESET
                              : RED   + "Unavailable" + RESET);
        }
    }

    static class Appointment {
        final String id, patientId, doctorId;

        Appointment(String id, String patientId, String doctorId) {
            this.id = id; this.patientId = patientId; this.doctorId = doctorId;
        }

        @Override public String toString() {
            return String.format("%-6s  Patient: %-6s  Doctor: %s",
                    id, patientId, doctorId);
        }
    }

    private static final Map<String, Patient>            patients       = new HashMap<>();
    private static final TreeMap<String, Patient>        sortedPatients = new TreeMap<>();
    private static final Map<String, Doctor>             doctors        = new HashMap<>();
    private static final Map<String, List<Doctor>>       specIndex      = new HashMap<>();
    private static final Map<String, Deque<Appointment>> doctorQueues   = new HashMap<>();
    private static final Map<String, Appointment>        appointments   = new HashMap<>();
    private static final PriorityQueue<Patient>          emergencyQueue = new PriorityQueue<>();

    private static String adminPassword = "admin123";

    public static void main(String[] args) {
        banner();
        boolean running = true;
        while (running) {
            mainMenu();
            switch (readInt("  Choice", 0, 3)) {
                case 1 -> patientArea();
                case 2 -> doctorLogin();
                case 3 -> adminLogin();
                case 0 -> running = false;
            }
        }
        ok("Thank you. Stay healthy!");
    }

    private static void mainMenu() {
        println("\n" + BOLD + CYAN
                + "  +--- HOSPITAL MANAGEMENT SYSTEM --------+" + RESET);
        println("  |  1. Patient Area                       |");
        println("  |  2. Doctor Login                       |");
        println("  |  3. Admin Login                        |");
        println("  |  0. Exit                               |");
        println("  +----------------------------------------+");
    }

    private static void patientArea() {
        boolean back = false;
        while (!back) {
            heading("PATIENT AREA");
            println("  1. New patient - Register & get your ID");
            println("  2. Existing patient - Enter your ID");
            println("  0. Back");
            switch (readInt("  Choice", 0, 2)) {
                case 1 -> registerNewPatient();
                case 2 -> existingPatientMenu();
                case 0 -> back = true;
            }
        }
    }

    private static void registerNewPatient() {
        heading("NEW PATIENT REGISTRATION");
        String name = readName("  Full Name");
        int    age  = readIntRange("  Age", 0, 150);
        String dis  = readStr("  Disease / Complaint");
        int    sev  = readIntRange("  Severity (1=Critical 5=Mild)", 1, 5);

        String pid = nextPid();
        Patient p  = new Patient(pid, name, age, dis, sev);
        patients.put(pid, p);
        sortedPatients.put(name + "_" + pid, p);

        println("\n" + GREEN + BOLD
                + "  +==========================================+\n"
                + "  |   Registration Successful!               |\n"
                + "  |                                          |\n"
                + "  |   Your Patient ID : " + CYAN + String.format("%-22s", pid) + GREEN + "|\n"
                + "  |   Remember this ID for future visits.    |\n"
                + "  +==========================================+" + RESET);
    }

    private static void existingPatientMenu() {
        heading("PATIENT IDENTIFICATION");
        String pid = readStr("  Enter your Patient ID (e.g. p1)");

        if (!pid.matches("p\\d+")) {
            warn("Invalid ID format. Patient IDs look like: p1, p2, p3");
            return;
        }
        Patient p = patients.get(pid);
        if (p == null) {
            warn("No patient found with ID '" + pid + "'. Please register first.");
            return;
        }

        ok("Welcome back, " + BOLD + p.name + RESET + "!");
        patientSession(pid);
    }

    private static void patientSession(String pid) {
        boolean active = true;
        while (active) {
            heading("PATIENT MENU");
            println("  1. View my profile");
            println("  2. Book an appointment");
            println("  3. View my appointments");
            println("  0. Exit patient area");
            switch (readInt("  Choice", 0, 3)) {
                case 1 -> viewMyProfile(pid);
                case 2 -> bookAsPatient(pid);
                case 3 -> viewMyAppointments(pid);
                case 0 -> active = false;
            }
        }
    }

    private static void viewMyProfile(String pid) {
        Patient p = patients.get(pid);
        patientHeader();
        println("  " + p);
        divider();
    }

    private static void bookAsPatient(String pid) {
        if (doctors.isEmpty()) {
            warn("No doctors are registered yet. Please visit the reception.");
            return;
        }
        long avail = doctors.values().stream().filter(d -> d.available).count();
        if (avail == 0) {
            warn("No doctors are currently available. Please try again later.");
            return;
        }
        println("\n" + BOLD + "  Available Doctors:" + RESET);
        doctorHeader();
        doctors.values().stream()
               .filter(d -> d.available)
               .forEach(d -> println("  " + d));
        divider();

        String did = readStr("  Enter Doctor ID to book (e.g. d1)");
        if (!did.matches("d\\d+")) {
            warn("Invalid ID format. Doctor IDs look like: d1, d2, d3");
            return;
        }
        Doctor d = doctors.get(did);
        if (d == null)    { warn("No doctor found with ID '" + did + "'."); return; }
        if (!d.available) { warn("Dr. " + d.name + " is not currently available."); return; }

        String aid = nextAid();
        Appointment a = new Appointment(aid, pid, did);
        appointments.put(aid, a);
        doctorQueues.get(did).addLast(a);
        ok("Appointment booked! Appointment ID: " + BOLD + aid + RESET);
    }

    private static void viewMyAppointments(String pid) {
        boolean found = false;
        apptHeader();
        for (Appointment a : appointments.values()) {
            if (a.patientId.equals(pid)) {
                println("  " + a);
                found = true;
            }
        }
        if (!found) warn("You have no booked appointments.");
        else divider();
    }

    private static void doctorLogin() {
        heading("DOCTOR LOGIN");
        println(YELLOW + "  (Your ID and password were given by the Admin.)" + RESET);

        String did = readStr("  Doctor ID (e.g. d1)");
        if (!did.matches("d\\d+")) {
            warn("Invalid ID format. Doctor IDs look like: d1, d2, d3");
            return;
        }
        Doctor d = doctors.get(did);
        if (d == null) {
            warn("No doctor found with ID '" + did + "'. Ask Admin to register you first.");
            return;
        }

        String pwd = readStr("  Password");
        if (!d.password.equals(pwd)) {
            warn("Incorrect password.");
            return;
        }

        ok("Welcome, Dr. " + BOLD + d.name + RESET + "!");
        doctorSession(did);
    }

    private static void doctorSession(String did) {
        Doctor me = doctors.get(did);
        boolean active = true;
        while (active) {
            heading("DOCTOR MENU - Dr. " + me.name + " (" + did + ")");
            println("  1. View my appointment queue");
            println("  2. Serve next patient (FIFO)");
            println("  3. Toggle my availability");
            println("  4. Look up a patient by ID");
            println("  5. Change my password");
            println("  0. Logout");
            switch (readInt("  Choice", 0, 5)) {
                case 1 -> showDoctorQueue(did);
                case 2 -> serveNext(did);
                case 3 -> toggleAvailability(did);
                case 4 -> lookupPatient();
                case 5 -> changeDoctorPassword(did);
                case 0 -> active = false;
            }
        }
        ok("Logged out, Dr. " + me.name + ".");
    }

    private static void showDoctorQueue(String did) {
        Deque<Appointment> q = doctorQueues.get(did);
        if (q == null || q.isEmpty()) { warn("Your appointment queue is empty."); return; }
        heading("YOUR QUEUE");
        int pos = 1;
        for (Appointment a : q) {
            Patient p = patients.get(a.patientId);
            String pname = (p != null) ? p.name : "Unknown";
            println("  [" + pos++ + "]  Appt " + a.id
                    + "  |  Patient: " + a.patientId + " (" + pname + ")");
        }
    }

    private static void serveNext(String did) {
        Deque<Appointment> q = doctorQueues.get(did);
        if (q == null || q.isEmpty()) { warn("No pending appointments."); return; }
        Appointment a = q.pollFirst();
        appointments.remove(a.id);
        Patient p = patients.get(a.patientId);
        ok("Now serving: " + BOLD + (p != null ? p.name : a.patientId) + RESET
                + "  (Appt ID: " + a.id + ")");
    }

    private static void toggleAvailability(String did) {
        Doctor d = doctors.get(did);
        d.available = !d.available;
        ok("Status updated -> "
                + (d.available ? GREEN + "AVAILABLE" : RED + "UNAVAILABLE") + RESET);
    }

    private static void lookupPatient() {
        String pid = readStr("  Patient ID (e.g. p1)");
        if (!pid.matches("p\\d+")) {
            warn("Invalid format. Patient IDs look like: p1, p2");
            return;
        }
        Patient p = patients.get(pid);
        if (p == null) { warn("No patient found with ID '" + pid + "'."); return; }
        patientHeader();
        println("  " + p);
        divider();
    }

    private static void changeDoctorPassword(String did) {
        Doctor d = doctors.get(did);
        heading("CHANGE PASSWORD");
        String current = readStr("  Current Password");
        if (!d.password.equals(current)) { warn("Incorrect current password."); return; }
        String newPwd = readPassword("  New Password (min 4 chars)");
        d.password = newPwd;
        ok("Password changed successfully.");
    }

    private static void adminLogin() {
        heading("ADMIN LOGIN");
        String pwd = readStr("  Admin Password");
        if (!adminPassword.equals(pwd)) {
            warn("Incorrect admin password.");
            return;
        }
        ok("Welcome, Admin!");
        adminSession();
    }

    private static void adminSession() {
        boolean active = true;
        while (active) {
            heading("ADMIN PANEL");
            println("  1. Manage Patients");
            println("  2. Manage Doctors");
            println("  3. Manage Appointments");
            println("  4. Emergency Triage");
            println("  5. Change Admin Password");
            println("  0. Logout");
            switch (readInt("  Choice", 0, 5)) {
                case 1 -> adminPatientMenu();
                case 2 -> adminDoctorMenu();
                case 3 -> adminApptMenu();
                case 4 -> emergencyMenu();
                case 5 -> changeAdminPassword();
                case 0 -> active = false;
            }
        }
        ok("Admin logged out.");
    }

    private static void changeAdminPassword() {
        heading("CHANGE ADMIN PASSWORD");
        String current = readStr("  Current Password");
        if (!adminPassword.equals(current)) { warn("Incorrect current password."); return; }
        String newPwd = readPassword("  New Password (min 4 chars)");
        adminPassword = newPwd;
        ok("Admin password changed successfully.");
    }

    private static void adminPatientMenu() {
        boolean back = false;
        while (!back) {
            heading("PATIENT MANAGEMENT");
            println("  1. Add patient");
            println("  2. List all patients (A-Z)");
            println("  3. Search patient by ID");
            println("  4. Delete patient");
            println("  0. Back");
            switch (readInt("  Choice", 0, 4)) {
                case 1 -> adminAddPatient();
                case 2 -> listPatients();
                case 3 -> adminSearchPatient();
                case 4 -> deletePatient();
                case 0 -> back = true;
            }
        }
    }

    private static void adminAddPatient() {
        heading("ADD PATIENT");
        String name = readName("  Full Name");
        int    age  = readIntRange("  Age", 0, 150);
        String dis  = readStr("  Disease / Complaint");
        int    sev  = readIntRange("  Severity (1=Critical 5=Mild)", 1, 5);

        String pid = nextPid();
        Patient p  = new Patient(pid, name, age, dis, sev);
        patients.put(pid, p);
        sortedPatients.put(name + "_" + pid, p);

        println("\n" + GREEN + BOLD
                + "  +==========================================+\n"
                + "  |   Patient Added Successfully!            |\n"
                + "  |                                          |\n"
                + "  |   Patient ID : " + CYAN + String.format("%-26s", pid) + GREEN + "|\n"
                + "  |   Give this ID to the patient.           |\n"
                + "  +==========================================+" + RESET);
    }

    private static void listPatients() {
        if (patients.isEmpty()) { warn("No patients registered."); return; }
        patientHeader();
        sortedPatients.values().forEach(p -> println("  " + p));
        divider();
    }

    private static void adminSearchPatient() {
        String id = readStr("  Patient ID (e.g. p1)");
        if (!id.matches("p\\d+")) {
            warn("Invalid format. Patient IDs look like: p1, p2"); return;
        }
        Patient p = patients.get(id);
        if (p == null) { warn("No patient found with ID '" + id + "'."); return; }
        patientHeader();
        println("  " + p);
        divider();
    }

    private static void deletePatient() {
        String id = readStr("  Patient ID to delete (e.g. p1)");
        if (!id.matches("p\\d+")) {
            warn("Invalid format. Patient IDs look like: p1, p2"); return;
        }
        Patient p = patients.remove(id);
        if (p == null) { warn("No patient found with ID '" + id + "'."); return; }
        sortedPatients.remove(p.name + "_" + p.id);
        ok("Patient '" + BOLD + p.name + RESET + "' (ID: " + id + ") removed.");
    }

    private static void adminDoctorMenu() {
        boolean back = false;
        while (!back) {
            heading("DOCTOR MANAGEMENT");
            println("  1. Register new doctor");
            println("  2. List all doctors");
            println("  3. Search by specialization");
            println("  4. Delete doctor");
            println("  0. Back");
            switch (readInt("  Choice", 0, 4)) {
                case 1 -> adminAddDoctor();
                case 2 -> listDoctors();
                case 3 -> searchBySpec();
                case 4 -> deleteDoctor();
                case 0 -> back = true;
            }
        }
    }

    private static void adminAddDoctor() {
        heading("REGISTER NEW DOCTOR");
        String name   = readName("  Full Name");
        String spec   = readStr("  Specialization");
        boolean avail = readBool("  Available now? (yes / no)");
        String pwd    = readPassword("  Set initial password for doctor (min 4 chars)");

        String did = nextDid();
        Doctor d   = new Doctor(did, name, spec, pwd, avail);
        doctors.put(did, d);
        specIndex.computeIfAbsent(spec.toLowerCase(), k -> new ArrayList<>()).add(d);
        doctorQueues.put(did, new ArrayDeque<>());

        println("\n" + GREEN + BOLD
                + "  +==========================================+\n"
                + "  |   Doctor Registered Successfully!        |\n"
                + "  |                                          |\n"
                + "  |   Doctor ID       : " + CYAN + String.format("%-22s", did) + GREEN + "|\n"
                + "  |   Initial Password: " + CYAN + String.format("%-22s", pwd) + GREEN + "|\n"
                + "  |   Share these with the doctor.           |\n"
                + "  |   They can change password after login.  |\n"
                + "  +==========================================+" + RESET);
    }

    private static void listDoctors() {
        if (doctors.isEmpty()) { warn("No doctors registered."); return; }
        doctorHeader();
        doctors.values().forEach(d -> println("  " + d));
        divider();
    }

    private static void searchBySpec() {
        String spec = readStr("  Specialization");
        List<Doctor> found = specIndex.getOrDefault(spec.toLowerCase(), List.of());
        if (found.isEmpty()) { warn("No doctors found for: '" + spec + "'."); return; }
        doctorHeader();
        found.forEach(d -> println("  " + d));
        divider();
    }

    private static void deleteDoctor() {
        String id = readStr("  Doctor ID to delete (e.g. d1)");
        if (!id.matches("d\\d+")) {
            warn("Invalid format. Doctor IDs look like: d1, d2"); return;
        }
        Doctor d = doctors.remove(id);
        if (d == null) { warn("No doctor found with ID '" + id + "'."); return; }
        List<Doctor> bucket = specIndex.get(d.specialization.toLowerCase());
        if (bucket != null) bucket.remove(d);
        doctorQueues.remove(id);
        ok("Doctor '" + BOLD + d.name + RESET + "' (ID: " + id + ") removed.");
    }

    private static void adminApptMenu() {
        boolean back = false;
        while (!back) {
            heading("APPOINTMENTS");
            println("  1. View all appointments");
            println("  2. View a doctor's queue");
            println("  0. Back");
            switch (readInt("  Choice", 0, 2)) {
                case 1 -> listAppointments();
                case 2 -> adminViewDoctorQueue();
                case 0 -> back = true;
            }
        }
    }

    private static void listAppointments() {
        if (appointments.isEmpty()) { warn("No appointments booked."); return; }
        apptHeader();
        appointments.values().forEach(a -> println("  " + a));
        divider();
    }

    private static void adminViewDoctorQueue() {
        String did = readStr("  Doctor ID (e.g. d1)");
        if (!did.matches("d\\d+")) {
            warn("Invalid format. Doctor IDs look like: d1, d2"); return;
        }
        if (!doctors.containsKey(did)) { warn("No doctor found with ID '" + did + "'."); return; }
        Deque<Appointment> q = doctorQueues.get(did);
        if (q.isEmpty()) { warn("Queue is empty for doctor " + did + "."); return; }
        heading("QUEUE - Dr. " + doctors.get(did).name + " (" + did + ")");
        int pos = 1;
        for (Appointment a : q) println("  [" + pos++ + "] " + a);
    }

    private static void emergencyMenu() {
        boolean back = false;
        while (!back) {
            heading("EMERGENCY TRIAGE");
            println("  1. Add patient to emergency queue");
            println("  2. View emergency queue");
            println("  3. Process next (most critical first)");
            println("  0. Back");
            switch (readInt("  Choice", 0, 3)) {
                case 1 -> addEmergency();
                case 2 -> viewEmergency();
                case 3 -> processEmergency();
                case 0 -> back = true;
            }
        }
    }

    private static void addEmergency() {
        String id = readStr("  Patient ID (e.g. p1)");
        if (!id.matches("p\\d+")) {
            warn("Invalid format. Patient IDs look like: p1, p2"); return;
        }
        Patient p = patients.get(id);
        if (p == null) { warn("No patient found with ID '" + id + "'."); return; }
        emergencyQueue.offer(p);
        ok("'" + p.name + "' added to emergency queue (severity " + p.severity + ").");
    }

    private static void viewEmergency() {
        if (emergencyQueue.isEmpty()) { warn("Emergency queue is empty."); return; }
        List<Patient> sorted = new ArrayList<>(emergencyQueue);
        Collections.sort(sorted);
        heading("EMERGENCY QUEUE - most critical first");
        patientHeader();
        sorted.forEach(p -> println("  " + p));
        divider();
    }

    private static void processEmergency() {
        if (emergencyQueue.isEmpty()) { warn("Emergency queue is empty."); return; }
        Patient p = emergencyQueue.poll();
        ok("Attending to: " + BOLD + p.name + RESET
                + "  |  Severity: " + severityLabel(p.severity));
    }

    private static void banner() {
        println(CYAN + BOLD);
        println("  +=====================================================+");
        println("  |       HOSPITAL MANAGEMENT SYSTEM  v4.0             |");
        println("  |           Role-Based Access Control                 |");
        println("  +=====================================================+" + RESET);
        println(YELLOW + "  Admin login -> Password: admin123" + RESET);
    }

    private static void patientHeader() {
        divider();
        println(BOLD + "  ID     Name                    Disease            Age  Severity" + RESET);
        divider();
    }

    private static void doctorHeader() {
        divider();
        println(BOLD + "  ID     Name                    Specialization      Status" + RESET);
        divider();
    }

    private static void apptHeader() {
        divider();
        println(BOLD + "  ID      Patient  Doctor  Details" + RESET);
        divider();
    }

    private static void divider()         { println("  " + "-".repeat(64)); }
    private static void heading(String t) { println("\n" + BLUE + BOLD + "  -- " + t + " --" + RESET); }
    private static void ok(String msg)    { println(GREEN  + "  [OK] " + msg + RESET); }
    private static void warn(String msg)  { println(YELLOW + "  [!]  " + msg + RESET); }
    private static void println(String s) { System.out.println(s); }

    private static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt + " [" + min + "-" + max + "]: ");
            String raw = sc.nextLine().trim();
            if (raw.isEmpty()) { warn("Input cannot be empty."); continue; }
            try {
                int v = Integer.parseInt(raw);
                if (v < min || v > max)
                    warn("Enter a number between " + min + " and " + max + ".");
                else
                    return v;
            } catch (NumberFormatException e) {
                warn("'" + raw + "' is not a valid number. Try again.");
            }
        }
    }

    private static int readIntRange(String prompt, int min, int max) {
        return readInt(prompt, min, max);
    }

    private static String readStr(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String s = sc.nextLine().trim();
            if (!s.isEmpty()) return s;
            warn("This field cannot be empty.");
        }
    }

    private static String readName(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String s = sc.nextLine().trim();
            if (s.isEmpty()) {
                warn("Name cannot be empty.");
            } else if (s.length() < 2) {
                warn("Name must be at least 2 characters.");
            } else if (!s.matches("[A-Za-z ]+")) {
                warn("Name can only contain letters and spaces.");
            } else {
                return s;
            }
        }
    }

    private static String readPassword(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String s = sc.nextLine().trim();
            if (s.isEmpty()) {
                warn("Password cannot be empty.");
            } else if (s.length() < 4) {
                warn("Password must be at least 4 characters.");
            } else {
                return s;
            }
        }
    }

    private static boolean readBool(String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            String s = sc.nextLine().trim().toLowerCase();
            if (s.equals("yes")) return true;
            if (s.equals("no"))  return false;
            warn("Please type 'yes' or 'no'.");
        }
    }

    private static String severityLabel(int sev) {
        return switch (sev) {
            case 1 -> RED    + "CRITICAL" + RESET;
            case 2 -> YELLOW + "SERIOUS"  + RESET;
            case 3 -> CYAN   + "MODERATE" + RESET;
            case 4 ->          "MINOR";
            case 5 -> GREEN  + "MILD"     + RESET;
            default ->         "UNKNOWN";
        };
    }
}
