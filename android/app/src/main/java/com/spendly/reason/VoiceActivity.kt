package com.spendly.reason

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.spendly.Store

/**
 * The voice box: a small card over whatever is on screen. Listens once, shows the words and the
 * category, saves, and closes. Opened straight from the notification's Speak button.
 */
class VoiceActivity : Activity() {
  private var recognizer: SpeechRecognizer? = null
  private var expenseId = -1L
  private lateinit var status: TextView
  private lateinit var heard: TextView
  private lateinit var pulse: android.view.View
  private var saved = false

  // Same colours as the app (src/ui/theme.ts), light and dark.
  private val dark by lazy {
    resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
      android.content.res.Configuration.UI_MODE_NIGHT_YES
  }
  private val surface get() = if (dark) 0xFF141B22.toInt() else Color.WHITE
  private val textColor get() = if (dark) 0xFFE8EDF2.toInt() else 0xFF0F172A.toInt()
  private val muted get() = if (dark) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
  private val accent get() = if (dark) 0xFF34D399.toInt() else 0xFF059669.toInt()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    expenseId = intent.getLongExtra(Prompter.EXTRA_EXPENSE_ID, -1)
    if (expenseId < 0) return finish()

    val pad = dp(28)
    val card = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      setPadding(pad, pad, pad, pad)
      background = GradientDrawable().apply { setColor(surface); cornerRadius = dp(28).toFloat() }
      elevation = dp(8).toFloat()
      setOnClickListener { if (!saved) listen() } // tap to try again
    }
    // Mic in a circle; a soft ring behind it grows with the voice level.
    val micSize = dp(76)
    val mic = android.widget.FrameLayout(this).apply {
      pulse = android.view.View(context).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent and 0x33FFFFFF) }
      }
      addView(pulse, android.widget.FrameLayout.LayoutParams(micSize, micSize, Gravity.CENTER))
      addView(
        android.widget.ImageView(context).apply {
          setImageResource(com.spendly.R.drawable.ic_mic)
          setColorFilter(if (dark) 0xFF04130D.toInt() else Color.WHITE)
          background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
          setPadding(dp(16), dp(16), dp(16), dp(16))
          contentDescription = "Listening"
        },
        android.widget.FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER),
      )
    }
    card.addView(mic, LinearLayout.LayoutParams(micSize + dp(24), micSize + dp(24)))
    card.addView(text(intent.getStringExtra(Prompter.EXTRA_LABEL) ?: "", 14f, muted).apply { gravity = Gravity.CENTER })
    status = text("", 22f, textColor).apply { gravity = Gravity.CENTER; setTypeface(typeface, android.graphics.Typeface.BOLD) }
      .also { card.addView(it) }
    heard = text("", 16f, accent).apply { gravity = Gravity.CENTER }.also { card.addView(it) }
    setContentView(
      LinearLayout(this).apply {
        gravity = Gravity.CENTER
        setPadding(dp(20), 0, dp(20), 0)
        setOnClickListener { finish() } // tap outside the card to close
        addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
      },
    )

    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
    else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
  }

  override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
    if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) listen()
    else status.text = "Microphone not allowed. Use Type in the notification."
  }

  private fun listen() {
    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
      status.text = "Speech recognition is not available. Use Type in the notification."
      return
    }
    recognizer?.destroy()
    recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
      setRecognitionListener(listener)
      startListening(
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Store.speechLanguage(this@VoiceActivity))
          .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
      )
    }
    status.text = "Kis liye?"
    heard.text = "Listening…"
  }

  private val listener = object : RecognitionListener {
    override fun onResults(results: Bundle) {
      val words = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
      if (words.isNullOrBlank()) return onError(SpeechRecognizer.ERROR_NO_MATCH)
      saved = true
      status.text = "“$words”"
      Prompter.saveReason(this@VoiceActivity, expenseId, words) { category ->
        runOnUiThread {
          heard.text = "✓  Saved as $category"
          pulse.animate().scaleX(1f).scaleY(1f).start()
          Prompter.cancel(this@VoiceActivity, expenseId)
          heard.postDelayed({ finish() }, 1500)
        }
      }
    }

    override fun onPartialResults(partial: Bundle) {
      partial.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { heard.text = it }
    }

    override fun onError(error: Int) {
      if (saved) return
      status.text = "Didn't catch that. Tap to try again, or use Type."
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {
      // rmsdB runs roughly -2..10; map it to a ring 1x..1.45x the mic.
      val scale = 1f + (rmsdB.coerceIn(0f, 10f) / 10f) * 0.45f
      pulse.animate().scaleX(scale).scaleY(scale).setDuration(90).start()
    }
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() { if (!saved) status.text = "…" }
    override fun onEvent(eventType: Int, params: Bundle?) {}
  }

  override fun onDestroy() {
    recognizer?.destroy()
    super.onDestroy()
  }

  private fun text(s: String, size: Float, color: Int) = TextView(this).apply {
    text = s
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    setPadding(0, dp(4), 0, dp(4))
  }

  private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
