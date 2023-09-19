package com.theslarty.ocho.ui.home

import android.R.attr.button
import android.content.pm.PackageManager
import android.media.MediaMetadata.METADATA_KEY_ALBUM
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.ocho.MainActivity
import com.theslarty.ocho.databinding.FragmentHomeBinding
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.theslarty.ocho.DataManager
import com.theslarty.ocho.Song

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?): View {

        val homeViewModel =
                ViewModelProvider(this).get(HomeViewModel::class.java)

        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textHome
        val textView2: TextView = binding.textHome2
        val derpButton: Button = binding.derpButton
        val nukeButton: Button = binding.nukeButton

        val context = context as MainActivity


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
//                val toast = Toast.makeText(context, "NO permission granted.", Toast.LENGTH_SHORT) // in Activity
//                toast.show()

//                if (ActivityCompat.shouldShowRequestPermissionRationale(context,
//                        android.Manifest.permission.READ_MEDIA_AUDIO))
//                {
//                    ActivityCompat.requestPermissions(context, arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO), 1)
//                }
//                else
//                {
                    ActivityCompat.requestPermissions(context, arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO), 1)
//                }
            }


            var downloadFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

            if (downloadFolder != null) {
                downloadFolder.walkTopDown().forEach {
                    println(it)

                    if (it.isDirectory())
                    {
                        return@forEach
                    }

                    var pathStr = it.toString()

                    if (DataManager.shared.db.doesSongExistAtPath(pathStr))
                    {
                        return@forEach
                    }

                    try
                    {
                        var mmr = MediaMetadataRetriever()
                        mmr.setDataSource(it.toString())
                        var title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        Log.d("LIZARD", "title "  + title)

                        DataManager.shared.db.addSong( Song(title, pathStr) )
                    }
                    catch(e: Throwable)
                    {
                    }

                }
            }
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