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
  private var saved = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    expenseId = intent.getLongExtra(Prompter.EXTRA_EXPENSE_ID, -1)
    if (expenseId < 0) return finish()

    val pad = dp(20)
    val card = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(pad, pad, pad, pad)
      background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(16).toFloat() }
      setOnClickListener { if (!saved) listen() } // tap to try again
    }
    card.addView(text(intent.getStringExtra(Prompter.EXTRA_LABEL) ?: "", 15f, Color.DKGRAY))
    status = text("", 20f, Color.BLACK).also { card.addView(it) }
    heard = text("", 17f, Color.rgb(0x22, 0x77, 0x55)).also { card.addView(it) }
    setContentView(
      LinearLayout(this).apply {
        gravity = Gravity.CENTER
        setPadding(dp(24), 0, dp(24), 0)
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
    status.text = "Listening… kis liye?"
    heard.text = ""
  }

  private val listener = object : RecognitionListener {
    override fun onResults(results: Bundle) {
      val words = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
      if (words.isNullOrBlank()) return onError(SpeechRecognizer.ERROR_NO_MATCH)
      saved = true
      status.text = "“$words”"
      Prompter.saveReason(this@VoiceActivity, expenseId, words) { category ->
        runOnUiThread {
          heard.text = "Saved: $category"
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
    override fun onRmsChanged(rmsdB: Float) {}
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
