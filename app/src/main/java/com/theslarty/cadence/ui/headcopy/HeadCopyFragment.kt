package com.theslarty.cadence.ui.headcopy

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.FragmentHeadCopyBinding
import com.theslarty.cadence.media.morse.Material
import com.theslarty.cadence.media.morse.Phase

class HeadCopyFragment : Fragment() {

    private var _binding: FragmentHeadCopyBinding? = null
    private val binding get() = _binding!!
    private val player get() = DataManager.shared.sessionPlayer
    private val trainer get() = player.morse

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHeadCopyBinding.inflate(inflater, container, false)

        binding.materialSpinner.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            Material.values().map { it.label })
        binding.materialSpinner.setSelection(trainer.material.ordinal)
        binding.materialSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?, view: View?, position: Int, id: Long,
                ) {
                    trainer.material = Material.values()[position]
                    update()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

        binding.allCharactersSwitch.isChecked = trainer.allCharacters
        binding.allCharactersSwitch.setOnCheckedChangeListener { _, checked ->
            trainer.allCharacters = checked
        }

        binding.overallSlower.setOnClickListener { trainer.changeOverallSpeed(-1); update() }
        binding.overallFaster.setOnClickListener { trainer.changeOverallSpeed(1); update() }
        binding.characterSlower.setOnClickListener { trainer.changeCharacterSpeed(-1); update() }
        binding.characterFaster.setOnClickListener { trainer.changeCharacterSpeed(1); update() }

        binding.startStopButton.setOnClickListener {
            if (trainer.enabled) {
                trainer.stop()
            } else {
                trainer.start(overSession = player.isCurrentlyPlayingSession())
            }
        }
        binding.repeatButton.setOnClickListener { trainer.repeat() }
        binding.skipButton.setOnClickListener { trainer.skip() }

        binding.drillButton.setOnClickListener {
            trainer.stop()
            startActivity(Intent(requireContext(), DrillActivity::class.java))
        }

        return binding.root
    }

    override fun onStart() {
        super.onStart()
        trainer.onChange = { update() }
        update()
    }

    override fun onStop() {
        trainer.onChange = null
        super.onStop()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun update() {
        val binding = _binding ?: return
        val playing = trainer.enabled

        binding.overallText.text = "Overall ${trainer.overallWpm} wpm"
        binding.characterText.text = "Characters ${trainer.characterWpm} wpm"
        binding.answerText.text = when {
            !playing -> ""
            trainer.phase == Phase.LISTEN -> "Listen…"
            trainer.phase == Phase.GUESS -> "Your guess?"
            trainer.phase == Phase.AGAIN -> "${trainer.answer?.uppercase()}\n(again)"
            else -> trainer.answer?.uppercase() ?: ""
        }

        binding.startStopButton.text = if (playing) "Stop" else "Start"
        binding.startStopButton.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                requireContext(), if (playing) R.color.crayola else R.color.npc_green
            )
        )
        binding.repeatButton.isEnabled = playing
        binding.skipButton.isEnabled = playing
    }
}
