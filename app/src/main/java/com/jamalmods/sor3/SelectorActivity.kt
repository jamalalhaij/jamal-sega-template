package com.jamalmods.sor3

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class SelectorActivity : AppCompatActivity() {

    private var selectedCharName = "AXEL"
    private var selectedCharIndex = 0
    private var selectedStageId = 1
    private val selectedCheats = BooleanArray(16) { false }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_selector)

        val charsContainer = findViewById<LinearLayout>(R.id.charsContainer)
        val stagesContainer = findViewById<LinearLayout>(R.id.stagesContainer)
        val cheatsContainer = findViewById<LinearLayout>(R.id.cheatsContainer)
        val tvSelectedStage = findViewById<TextView>(R.id.tvSelectedStage)
        val btnStartBattle = findViewById<Button>(R.id.btnStartBattle)
        val btnBackHome = findViewById<Button>(R.id.btnBackHome)

        val cfg = try {
            JSONObject(assets.open("game_config.json").bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            JSONObject()
        }

        // الشخصيات
        val charButtons = mutableListOf<Button>()
        val charsArr = cfg.optJSONArray("characters")
        if (charsArr != null && charsArr.length() > 0) {
            for (i in 0 until charsArr.length()) {
                val obj = charsArr.getJSONObject(i)
                val name = obj.optString("name", "P${i + 1}")
                val btn = Button(this).apply {
                    text = name
                    setTextColor(if (i == 0) Color.BLACK else Color.WHITE)
                    setBackgroundColor(if (i == 0) Color.parseColor("#F5C518") else Color.parseColor("#2B2B36"))
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        140
                    ).apply { setMargins(8, 0, 8, 0) }
                    layoutParams = lp
                    setOnClickListener {
                        selectedCharIndex = i
                        selectedCharName = name
                        charButtons.forEachIndexed { idx, b ->
                            b.setBackgroundColor(if (idx == i) Color.parseColor("#F5C518") else Color.parseColor("#2B2B36"))
                            b.setTextColor(if (idx == i) Color.BLACK else Color.WHITE)
                        }
                        btnStartBattle.text = "ابدأ القتال / $selectedCharName"
                    }
                }
                if (i == 0) {
                    selectedCharName = name
                    btnStartBattle.text = "ابدأ القتال / $selectedCharName"
                }
                charButtons.add(btn)
                charsContainer.addView(btn)
            }
        }

        // المراحل
        val stageButtons = mutableListOf<Button>()
        val stagesArr = cfg.optJSONArray("stages")
        if (stagesArr != null && stagesArr.length() > 0) {
            for (i in 0 until stagesArr.length()) {
                val obj = stagesArr.getJSONObject(i)
                val id = obj.optInt("id", i + 1)
                val label = obj.optString("name", "المرحلة $id")
                val btn = Button(this).apply {
                    text = "$id"
                    setTextColor(if (i == 0) Color.BLACK else Color.WHITE)
                    setBackgroundColor(if (i == 0) Color.parseColor("#F5C518") else Color.parseColor("#2B2B36"))
                    val lp = LinearLayout.LayoutParams(120, 110).apply { setMargins(8, 0, 8, 0) }
                    layoutParams = lp
                    setOnClickListener {
                        selectedStageId = id
                        tvSelectedStage.text = label
                        stageButtons.forEachIndexed { idx, b ->
                            b.setBackgroundColor(if (idx == i) Color.parseColor("#F5C518") else Color.parseColor("#2B2B36"))
                            b.setTextColor(if (idx == i) Color.BLACK else Color.WHITE)
                        }
                    }
                }
                stageButtons.add(btn)
                stagesContainer.addView(btn)
            }
        }

        // الغش الاختياري
        val cheatsArr = cfg.optJSONArray("cheats")
        if (cheatsArr != null && cheatsArr.length() > 0) {
            for (i in 0 until minOf(cheatsArr.length(), 16)) {
                val obj = cheatsArr.getJSONObject(i)
                val name = obj.optString("name", "غش ${i + 1}")
                val btn = Button(this).apply {
                    text = name
                    textSize = 11f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.parseColor("#2B2B36"))
                    val lp = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply { setMargins(6, 0, 6, 0) }
                    layoutParams = lp
                    setOnClickListener {
                        selectedCheats[i] = !selectedCheats[i]
                        if (selectedCheats[i]) {
                            setBackgroundColor(Color.parseColor("#F5C518"))
                            setTextColor(Color.BLACK)
                        } else {
                            setBackgroundColor(Color.parseColor("#2B2B36"))
                            setTextColor(Color.WHITE)
                        }
                    }
                }
                cheatsContainer.addView(btn)
            }
        }

        btnStartBattle.setOnClickListener {
            val intent = Intent(this, GameActivity::class.java).apply {
                putExtra("char_index", selectedCharIndex)
                putExtra("stage_id", selectedStageId)
                putExtra("cheats_enabled", selectedCheats)
            }
            startActivity(intent)
        }

        btnBackHome.setOnClickListener { finish() }
    }
}
