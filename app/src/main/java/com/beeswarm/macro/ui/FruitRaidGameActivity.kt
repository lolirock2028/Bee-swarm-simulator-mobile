package com.beeswarm.macro.ui

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.beeswarm.macro.R
import com.google.android.material.button.MaterialButton

class FruitRaidGameActivity : AppCompatActivity() {

    private lateinit var gameView: FruitRaidGameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fruit_raid)

        val hudWave = findViewById<TextView>(R.id.hudWave)
        val hudHp = findViewById<TextView>(R.id.hudHp)
        val hudEnergy = findViewById<TextView>(R.id.hudEnergy)
        val hudFruit = findViewById<TextView>(R.id.hudFruit)

        gameView = findViewById<FruitRaidGameView>(R.id.gameView)
        gameView.onHudUpdate = { state ->
            hudWave.text = getString(R.string.game_wave_fmt, state.wave)
            hudHp.text = getString(R.string.game_hp_fmt, state.hp)
            hudEnergy.text = getString(R.string.game_energy_fmt, state.energy)
            hudFruit.text = getString(R.string.game_fruit_fmt, state.fruit)
        }

        findViewById<MaterialButton>(R.id.btnFruit).setOnClickListener {
            gameView.cycleFruit()
        }
        findViewById<MaterialButton>(R.id.btnSkill).setOnClickListener {
            gameView.castSkill()
        }
    }

    override fun onResume() {
        super.onResume()
        gameView.resume()
    }

    override fun onPause() {
        gameView.pause()
        super.onPause()
    }
}
