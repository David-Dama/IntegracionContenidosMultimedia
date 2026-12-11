package com.example.reproductormedia3

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var playbackViewModel: PlaybackViewModel
    private lateinit var playerView: PlayerView
    private lateinit var statusView: TextView
    private lateinit var errorView: TextView
    private lateinit var retryButton: Button
    private lateinit var titleView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val content = findViewById<View>(R.id.root_container)
        val initialLeft = content.paddingLeft
        val initialTop = content.paddingTop
        val initialRight = content.paddingRight
        val initialBottom = content.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(content) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                initialLeft + systemBars.left,
                initialTop + systemBars.top,
                initialRight + systemBars.right,
                initialBottom + systemBars.bottom
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(content)

        playbackViewModel = ViewModelProvider(this)[PlaybackViewModel::class.java]
        playerView = findViewById(R.id.player_view)
        statusView = findViewById(R.id.player_status)
        errorView = findViewById(R.id.player_error)
        retryButton = findViewById(R.id.retry_button)
        titleView = findViewById(R.id.track_title)

        playerView.player = playbackViewModel.player
        findViewById<Button>(R.id.previous_button).setOnClickListener {
            playbackViewModel.moveTrack(-1)
        }
        findViewById<Button>(R.id.next_button).setOnClickListener {
            playbackViewModel.moveTrack(1)
        }
        retryButton.setOnClickListener { playbackViewModel.retry() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    playbackViewModel.status.collect { statusView.text = it }
                }
                launch {
                    playbackViewModel.errorMessage.collect { message ->
                        errorView.text = message.orEmpty()
                        errorView.visibility = if (message == null) View.GONE else View.VISIBLE
                        retryButton.visibility = if (message == null) View.GONE else View.VISIBLE
                    }
                }
                launch {
                    playbackViewModel.trackTitle.collect { titleView.text = it }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (::playbackViewModel.isInitialized) playbackViewModel.onAppForegrounded()
    }

    override fun onStop() {
        if (!isChangingConfigurations && ::playbackViewModel.isInitialized) {
            playbackViewModel.onAppBackgrounded()
        }
        super.onStop()
    }

    override fun onDestroy() {
        playerView.player = null
        super.onDestroy()
    }
}
