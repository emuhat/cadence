package com.theslarty.ocho.ui.session_player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.ocho.databinding.FragmentSessionPlayerBinding

class SessionPlayerFragment : Fragment() {

    private var _binding: FragmentSessionPlayerBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        val sessionPlayerViewModel =
                ViewModelProvider(this).get(SessionPlayerViewModel::class.java)

        _binding = FragmentSessionPlayerBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textSessionPlayer
        sessionPlayerViewModel.text.observe(viewLifecycleOwner) {
            textView.text = it
        }
        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}