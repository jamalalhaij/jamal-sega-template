package com.jamalmods.sor3

import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnResume = findViewById<Button>(R.id.btnResume)
        val btnNewGame = findViewById<Button>(R.id.btnNewGame)
        val btnStages = findViewById<Button>(R.id.btnStages)
        val btnCharacters = findViewById<Button>(R.id.btnCharacters)
        val btnCheats = findViewById<Button>(R.id.btnCheats)
        val btnSave = findViewById<Button>(R.id.btnSave)
        val btnExit = findViewById<Button>(R.id.btnExit)

        btnResume.setOnClickListener {
            Toast.makeText(this, "استئناف اللعب...", Toast.LENGTH_SHORT).show()
        }

        btnNewGame.setOnClickListener {
            Toast.makeText(this, "بدء لعبة جديدة: Streets of Rage 3", Toast.LENGTH_SHORT).show()
        }

        btnStages.setOnClickListener {
            Toast.makeText(this, "فتح قائمة المراحل...", Toast.LENGTH_SHORT).show()
        }

        btnCharacters.setOnClickListener {
            Toast.makeText(this, "فتح قائمة الشخصيات...", Toast.LENGTH_SHORT).show()
        }

        btnCheats.setOnClickListener {
            Toast.makeText(this, "فتح أكواد الغش...", Toast.LENGTH_SHORT).show()
        }

        btnSave.setOnClickListener {
            Toast.makeText(this, "فتح خانات الحفظ...", Toast.LENGTH_SHORT).show()
        }

        btnExit.setOnClickListener {
            finishAffinity()
        }
    }
}
