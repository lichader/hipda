package com.lichader.hipdanext.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.lichader.hipdanext.ui.main.MainScreenActivity

class IntentActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent()
    }

    private fun handleIntent() {
        val intent = Intent(this, MainScreenActivity::class.java)
        val srcIntent = getIntent()
        if (srcIntent != null) {
            intent.action = srcIntent.action
            intent.putExtras(srcIntent)
            intent.data = srcIntent.data
        }

        var clearActivities = !HiApplication.isAppVisible()
        val args = FragmentUtils.parse(intent)
        if (!clearActivities) {
            clearActivities = args is FragmentArgs.Forum
        }
        if (clearActivities) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            ActivityCompat.startActivity(this, intent, null)
        } else if (args != null && args.isMainScreenPage) {
            // The page is in the main screen, which comes back to the front and opens it.
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            ActivityCompat.startActivity(this, intent, null)
        } else {
            if (args != null) {
                FragmentUtils.show(this, args)
            }
        }
        finish()
    }
}
