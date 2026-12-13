package com.example.smartbudget;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/**
 * Firebase Cloud Messaging: shows notifications sent from the Firebase console
 * (for example monthly saving reminders) while the app is open.
 */
public class BudgetMessagingService extends FirebaseMessagingService {

    @Override
    public void onMessageReceived(RemoteMessage message) {
        String title = getString(R.string.app_name);
        String body = null;
        if (message.getNotification() != null) {
            if (message.getNotification().getTitle() != null) {
                title = message.getNotification().getTitle();
            }
            body = message.getNotification().getBody();
        } else if (message.getData().containsKey("message")) {
            body = message.getData().get("message");
        }
        if (body != null) {
            NotificationHelper.show(this, title, body);
        }
    }

    @Override
    public void onNewToken(String token) {
        SyncManager.saveToken(getApplicationContext(), token);
    }
}
