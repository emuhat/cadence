package com.theslarty.cadence.ui.debug

import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.text.method.ScrollingMovementMethod
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.core.SongScanner
import com.theslarty.cadence.databinding.FragmentDebugBinding
import com.theslarty.cadence.ui.MainActivity
import com.theslarty.cadence.ui.songedit.TapBPMActivity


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
                service_channel,
                "My Service Channel",
                NotificationManager.IMPORTANCE_DEFAULT
            )

            Log.d("LIZARD", "notify 1")

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(notificationChannel)

            Log.d("LIZARD", "notify 2")
        }

        val notification = NotificationCompat.Builder(this, service_channel)
            .setContentTitle("My Foreground Service")
            .setContentText("Lizard!!!")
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
    private var _scanner = SongScanner()
//    private var _service = MyForegroundService(requireContext())

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!
    private lateinit var _playLogTextView: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {

        val debugViewModel =
            ViewModelProvider(this).get(DebugViewModel::class.java)

        _binding = FragmentDebugBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView2: TextView = binding.textHome2
        val derpButton: Button = binding.derpButton
        val stopScanButton: Button = binding.stopScanButton
        val nukeButton: Button = binding.nukeButton
        val awesomeButton: Button = binding.awesomeButton
        val exportButton: Button = binding.exportButton
        val importButton: Button = binding.importButton
        val tapButton: Button = binding.tapButton

        _playLogTextView = binding.playLogThing

        val context = context as MainActivity


        val onNewSongFound: (Int) -> Unit = { name: Int ->
            Log.d("LIZARD", "new song found " + name)
            textView2.text = "found songs: " + name
        }

        _scanner.setOnNewSongFound(onNewSongFound)

        val onFinished: () -> Unit = { ->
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


        awesomeButton.setOnClickListener(View.OnClickListener {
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

        derpButton.setOnClickListener(View.OnClickListener {

            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            ) {
            } else {
                ActivityCompat.requestPermissions(
                    context,
                    arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO),
                    1
                )
            }

            textView2.text = "scanning"
            _scanner.startScan()

            return@OnClickListener
        })

        debugViewModel.text.observe(viewLifecycleOwner) {
            textView2.text = "debuggy"
        }

        _playLogTextView.text = DataManager.shared.sessionPlayer.playLog.toString()
        _playLogTextView.setMovementMethod(ScrollingMovementMethod())
        _playLogTextView.setHorizontallyScrolling(true)

        DataManager.shared.sessionPlayer.playLog.setMessageAddedNotification {
            _playLogTextView.text = DataManager.shared.sessionPlayer.playLog.toString()
        }

        return root
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}