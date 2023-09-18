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

    private var _items = mutableListOf<String>()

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
        val checkButton: Button = binding.checkButton

        val context = context as MainActivity



        checkButton.setOnClickListener(View.OnClickListener {
            val toast = Toast.makeText(context, "CHECK.", Toast.LENGTH_SHORT) // in Activity
            toast.show()

            Log.d("LIZARD", "PreCheck")
            DataManager.shared.db.countSongs()
            Log.d("LIZARD", "PostCheck")
        })


        nukeButton.setOnClickListener(View.OnClickListener {
                val toast = Toast.makeText(context, "NUKE.", Toast.LENGTH_SHORT) // in Activity
                toast.show()

            Log.d("LIZARD", "PreNuke")
            DataManager.shared.db.nuke()
            Log.d("LIZARD", "PostNuke")
        })


        derpButton.setOnClickListener(View.OnClickListener {

            _items.clear()
            _items.add("four")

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
                _items.add(downloadFolder.toString())
                downloadFolder.walkTopDown().forEach {
                    println(it)

                    if (it.isDirectory())
                    {
                        return@forEach
                    }

                    try
                    {
                        var mmr = MediaMetadataRetriever()
                        mmr.setDataSource(it.toString())
                        var title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        Log.d("LIZARD", "title "  + title)

                        DataManager.shared.db.addSong( Song(title, it.toString()) )
                    }
                    catch(e: Throwable)
                    {

                    }


                    var pathStr = it.toString().lowercase()

                    var dotIndex = pathStr.lastIndexOf(".")
                    if (dotIndex == -1) {
                        return@forEach
                    }



                    var extension = pathStr.substring(dotIndex)
                    if (extension != ".mp3") {
                        return@forEach
                    }

                    Log.d("LIZARD", "ext "  + extension)

                    _items.add(pathStr)
                }
            }

            val lv = binding.userlist //context.findViewById(android.R.id.userlist) as ListView
            val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, _items.toTypedArray())
            lv.adapter = adapter
        })


        homeViewModel.text.observe(viewLifecycleOwner) {
            textView.text = "suckit"
            textView2.text = "suckit2"
        }

        _items.add("one")
        _items.add("two")
        _items.add("three")



        val lv = binding.userlist //context.findViewById(android.R.id.userlist) as ListView
        val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, _items.toTypedArray())
        lv.adapter = adapter

        return root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}