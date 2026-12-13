# Smart Budget Manager

An Android application for budget planning, salary distribution, expense tracking, and financial recommendations. 
Developed for the Mobile Application Development course at Al-Baha University.

## 👥 Group Members
*   **Rimas Saleh** - 445007567
*   **Yara Sultan** - 445004986
*   **Ghadi Mutair** - 445005640

*Course Coordinator: Dr. Sonia LAJMI*
*Group Extra Feature: Group 9 – Budget Challenges*

## ✨ Features
*   **Budget Planning:** Create personal or family budgets, enter salary and extra income.
*   **Salary Distribution:** Auto or manual distribution using percentages across 6 categories (Essential, Food, Transport, Bills, Savings, Entertainment).
*   **Expense Tracking:** Add, edit, and delete expenses with category linking and location tagging.
*   **Dashboard & Reports:** Visual progress bars, smart recommendations, and real-time exchange rates.
*   **Smart Alerts:** Warnings when approaching or exceeding budget limits.
*   **Sensors & Web Services:** Shake to add expense, auto dark mode (Light sensor), GPS location, and ExchangeRate-API integration.
*   **Budget Challenges (Group 9):** Weekly/Monthly challenges with automated progress tracking.
*   **Cloud Sync:** Firebase Authentication, Firestore offline sync, and FCM notifications.

## 🚀 How to Open and Run the Project
1. Download or clone this repository: 
   `git clone https://github.com/rimasgh2005/SmartBudgetManager.git`
2. Open the project in **Android Studio**.
3. **Firebase Setup (Important):**
   *   This project uses Firebase. You need to create a Firebase project.
   *   Register the app using the package name: `com.example.smartbudget`.
   *   Download the `google-services.json` file and place it inside the `app/` folder.
   *   Enable **Email/Password Authentication** and create a **Firestore Database**.
4. Sync the project with Gradle files and run it on an emulator or physical device (Minimum API 24).

## 🛠️ Technologies Used
*   **Language:** Java
*   **Local Storage:** SQLite
*   **Cloud & Backend:** Firebase (Auth, Firestore, FCM)
*   **External API:** ExchangeRate-API
*   **Hardware:** Accelerometer, GPS, Ambient Light Sensor
