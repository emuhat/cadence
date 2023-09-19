package com.theslarty.ocho.ui.home

import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.ocho.DataManager
import com.theslarty.ocho.MainActivity
import com.theslarty.ocho.Song
import com.theslarty.ocho.SongScanner
import com.theslarty.ocho.databinding.FragmentHomeBinding




class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private var _scanner = SongScanner()

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    fun blam(lmbd: (Int) -> Unit)
    {
        lmbd(42)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {

        val homeViewModel =
                ViewModelProvider(this).get(HomeViewModel::class.java)

        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textHome
        val textView2: TextView = binding.textHome2
        val derpButton: Button = binding.derpButton
        val stopScanButton: Button = binding.stopScanButton
        val nukeButton: Button = binding.nukeButton

        val context = context as MainActivity


        val onNewSongFound : (Int) -> Unit = { name: Int ->
            Log.d("LIZARD", "new song found " + name)
            textView2.text = "found songs: " + name
        }

        _scanner.setOnNewSongFound(onNewSongFound)

        val onFinished : () -> Unit = {  ->
            Log.d("LIZARD", "scan finished")
            textView2.text = "done scanning"
        }

        _scanner.setOnFinished(onFinished)


        stopScanButton.setOnClickListener(View.OnClickListener {
            _scanner.stopScan()
        })

        nukeButton.setOnClickListener(View.OnClickListener {
                val toast = Toast.makeText(context, "NUKE.", Toast.LENGTH_SHORT) // in Activity
                toast.show()

            Log.d("LIZARD", "PreNuke")
            DataManager.shared.db.nuke()
            Log.d("LIZARD", "PostNuke")
        })



        derpButton.setOnClickListener(View.OnClickListener {

            if (ContextCompat.checkSelfPermission(context,
                    android.Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED)
            {
            }
            else
            {
                ActivityCompat.requestPermissions(context, arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO), 1)
            }

            textView2.text = "scanning"
            _scanner.startScan()

            return@OnClickListener

        })


        homeViewModel.text.observe(viewLifecycleOwner) {
            textView.text = "suckit"
            textView2.text = "suckit2"
        }


        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}