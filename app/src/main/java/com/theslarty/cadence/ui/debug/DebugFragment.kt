package com.theslarty.cadence.ui.debug

import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView.OnItemClickListener
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.core.TestCases
import com.theslarty.cadence.databinding.FragmentDebugBinding
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.ui.MainActivity
import com.theslarty.cadence.ui.song_editor.SongEditActivity
import com.theslarty.cadence.ui.song_editor.TapBPMActivity


class MyForegroundService : Service() {

    companion object {
        val service_channel = "awesomeServiceChannel"
    }

    override fun onBind(intent: Intent?): IBinder? {
        // Return null if your service doesn't support binding.
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        Log.d("LIZARD", "notify 0")

        // Create a notification channel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationChannel = NotificationChannel(
                service_channel, "My Service Channel", NotificationManager.IMPORTANCE_DEFAULT
            )

            Log.d("LIZARD", "notify 1")

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(notificationChannel)

            Log.d("LIZARD", "notify 2")
        }

        val notification = NotificationCompat.Builder(this, service_channel)
            .setContentTitle("My Foreground Service").setContentText("Lizard!!!")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setSmallIcon(R.drawable.ic_stat_name) // You can uncomment this line if you have a valid icon.
            .build()

        Log.d("LIZARD", "notify 3")

        startForeground(1, notification)

        Log.d("LIZARD", "notify 4")

        return START_STICKY
    }
}

class HomeFragment : Fragment() {

    private var _binding: FragmentDebugBinding? = null

//    private var _service = MyForegroundService(requireContext())

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!
    private lateinit var _testCaseList: ListView
    private lateinit var _fromButton: Button
    private lateinit var _toButton: Button
    private lateinit var _fromTitle: TextView
    private lateinit var _toTitle: TextView

    private lateinit var _testCases: TestCases
    private lateinit var _context: Context

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {

        val debugViewModel = ViewModelProvider(this).get(DebugViewModel::class.java)

        _binding = FragmentDebugBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView2: TextView = binding.textHome2
        val nukeButton: Button = binding.nukeButton
        val nukePlaylistsButton: Button = binding.nukePlaylistsButton
        val exportButton: Button = binding.exportButton
        val importButton: Button = binding.importButton
        val tapButton: Button = binding.tapButton
        _fromButton = binding.fromTestButton
        _toButton = binding.toTestButton
        _fromTitle = binding.fromSongTitle
        _toTitle = binding.toSongTitle

        val context = context as MainActivity
        _context = context as MainActivity

        _testCases = TestCases(context)

        nukeButton.setOnClickListener(View.OnClickListener {


            AlertDialog.Builder(getContext()).setTitle("Nuke")
                .setMessage("Are you sure you want to nuke?")
                .setPositiveButton("Nuke", DialogInterface.OnClickListener { dialog, which ->


                    AlertDialog.Builder(getContext()).setTitle("About to Nuke")
                        .setMessage("Really sure?")
                        .setPositiveButton(
                            "Nuke",
                            DialogInterface.OnClickListener { dialog, which ->

                                val toast = Toast.makeText(
                                    context,
                                    "NUKE.",
                                    Toast.LENGTH_SHORT
                                ) // in Activity
                                toast.show()
                                Log.d("LIZARD", "PreNuke")
                                DataManager.shared.db.nuke()
                                Log.d("LIZARD", "PostNuke")

                            }).setNegativeButton("Cancel", null).show()


                }).setNegativeButton("Cancel", null).show()
        })


        nukePlaylistsButton.setOnClickListener(View.OnClickListener {

            AlertDialog.Builder(getContext()).setTitle("About to Nuke Playlists")
                .setMessage("Nuke Playlists?")
                .setPositiveButton(
                    "Nuke",
                    DialogInterface.OnClickListener { dialog, which ->

                        val toast = Toast.makeText(
                            context,
                            "NUKE PLAYLISTS.",
                            Toast.LENGTH_SHORT
                        ) // in Activity
                        toast.show()
                        DataManager.shared.db.nukeAllPlaylists()

                    }).setNegativeButton("Cancel", null).show()
//            DataManager.shared.db.awesome()

            // https://medium.com/@engineermuse/foreground-services-in-android-e131a863a33d
//            try {
//                val myServiceIntent = Intent(context, MyForegroundService::class.java)
//                context.startForegroundService(myServiceIntent)
//            } catch (e: Exception) {
//                val toast = Toast.makeText(context, "Dangit", Toast.LENGTH_SHORT) // in Activity
//                toast.show()
//            }
        })


        exportButton.setOnClickListener(View.OnClickListener {
            AlertDialog.Builder(getContext()).setTitle("Export Songs")
                .setMessage("Are you sure you want to export?")
                .setPositiveButton("Export", DialogInterface.OnClickListener { dialog, which ->
                    DataManager.shared.db.export()
                }).setNegativeButton("Cancel", null).show()
        })

        importButton.setOnClickListener(View.OnClickListener {
            AlertDialog.Builder(getContext()).setTitle("Import Songs")
                .setMessage("Are you sure you want to import?")
                .setPositiveButton("Import", DialogInterface.OnClickListener { dialog, which ->
                    DataManager.shared.db.import()
                }).setNegativeButton("Cancel", null).show()
        })

        tapButton.setOnClickListener(View.OnClickListener {
            val myIntent = Intent(getContext(), TapBPMActivity::class.java)
            startActivity(myIntent)
        })

        debugViewModel.text.observe(viewLifecycleOwner) {
            textView2.text = "debuggy"
        }

        _fromButton.setOnClickListener(View.OnClickListener {
//            _testCases.test()
            _testCases.loadRandomFrom()
            updateSongLabels()
        })

        _toButton.setOnClickListener(View.OnClickListener {
            _testCases.loadRandomTo()
            updateSongLabels()
//            _testCases.add()
//            _testCaseList.adapter = ArrayAdapter<String>(
//                context,
//                R.layout.simple_list_item,
//                R.id.textView,
//                _testCases.getArray()
//            )
        })

        binding.testPlayRandomButton.setOnClickListener(View.OnClickListener {
            var player = DataManager.shared.sessionPlayer

            if (player.curState == SessionPlayer.State.PLAYING) {
                player.stopPlaying()
            } else {
                _testCases.loadRandom()
                updateSongLabels()
                _testCases.playTestCase()
            }
        })

        binding.testPlayBelowButton.setOnClickListener(View.OnClickListener {
            var player = DataManager.shared.sessionPlayer

            if (player.curState == SessionPlayer.State.PLAYING) {
                player.stopPlaying()
            } else {
                _testCases.playTestCase()
            }
        })

        _testCaseList = binding.testcaseList
        _testCaseList.setOnItemClickListener(OnItemClickListener { parent, view, position, id -> // Get the selected item text from ListView
            _testCases.loadAt(position)
            updateSongLabels()
        })

        binding.testAddButton.setOnClickListener(View.OnClickListener {
            _testCases.add()
            updateList()
        })

        binding.testRemoveButton.setOnClickListener(View.OnClickListener {
            _testCases.remove()
            updateList()
            updateSongLabels()
        })

        _fromTitle.setOnClickListener(View.OnClickListener {
            if (_testCases.from != null) {
                val myIntent = Intent(activity, SongEditActivity::class.java)
                myIntent.putExtra("songid", _testCases.from!!.value)
                context.startActivityForResult(myIntent, 0)
            }
        })

        _toTitle.setOnClickListener(View.OnClickListener {
            if (_testCases.from != null) {
                val myIntent = Intent(activity, SongEditActivity::class.java)
                myIntent.putExtra("songid", _testCases.to!!.value)
                context.startActivityForResult(myIntent, 0)
            }
        })

        updateList()
        updateSongLabels()

        return root
    }

    private fun updateSongLabels() {
        _fromTitle.text = _testCases.fromSongString()
        _toTitle.text = _testCases.toSongString()
    }

    private fun updateList() {
        _testCaseList.adapter = ArrayAdapter<String>(
            _context, R.layout.simple_list_item, R.id.textView, _testCases.getArray()
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}