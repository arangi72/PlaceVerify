package `in`.cloudignite.placeverify.data.messaging

import `in`.cloudignite.placeverify.data.repository.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PlaceVerifyMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (Firebase.auth.currentUser != null) {
            serviceScope.launch {
                UserRepository(applicationContext).registerDeviceToken(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"]
        val opportunityId = data["opportunityId"]
        val title = data["title"] ?: message.notification?.title ?: "PlaceVerify Update"
        val body = data["body"] ?: message.notification?.body ?: "Tap to view campus placement details."

        NotificationHelper.showOpportunityNotification(
            context = applicationContext,
            type = type,
            opportunityId = opportunityId,
            title = title,
            body = body
        )
    }
}
