package com.example.voltage.ui.sendData

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.voltage.databinding.FragmentSlideshowBinding
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import com.example.voltage.MainActivity
import com.example.voltage.bluetooth.BluetoothHandler
import com.example.voltage.bluetooth.BluetoothReceiver
import java.io.File

class SendDataFragment : Fragment() {

    private var _binding: FragmentSlideshowBinding? = null
    private val binding get() = _binding!!

    private lateinit var mapView: MapView
    private lateinit var locationOverlay: MyLocationNewOverlay
    private lateinit var locationDatabaseHelper: LocationHistoryDatabaseHelper
    private lateinit var bluetoothReceiver: BluetoothReceiver
    private lateinit var bluetoothHandler: BluetoothHandler
    private val receivedFilePaths = mutableListOf<File>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSlideshowBinding.inflate(inflater, container, false)
        val root: View = binding.root

        // Initialize the MapView
        mapView = binding.mapView
        Configuration.getInstance().load(requireContext(), requireContext().getSharedPreferences("osmdroid", 0))
        mapView.setMultiTouchControls(true)

        // Initialize location components
        locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(requireContext()), mapView)
        locationOverlay.enableMyLocation()
        mapView.overlays.add(locationOverlay)

        // Initialize database helper
        locationDatabaseHelper = LocationHistoryDatabaseHelper(requireContext())
        updateMapWithLatestLocation()

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeBluetoothHandler()
        bluetoothReceiver = bluetoothHandler.bluetoothReceiver

        // Set up the button click listener
        binding.sendLocationButton.setOnClickListener {
            bluetoothReceiver.sendData("Send Files\n")
            bluetoothReceiver.listenForData()
            processIncomingDataAndSendEmail()
        }
    }

    private fun processIncomingDataAndSendEmail() {
        bluetoothReceiver.setFileTransferCallback(object : BluetoothReceiver.FileTransferCallback {
            private var currentFileName: String? = null
            private val fileBuffer = StringBuilder()

            override fun onFileReceived(fileName: String, fileContent: ByteArray) {
                // Handled by BluetoothReceiver; not needed here for chunks
            }

            override fun onMarkerReceived(marker: String, data: String?) {
                when {
                    marker == "STARTED\n" -> {
                        receivedFilePaths.clear()
                        Log.d("BluetoothReceiver", "File transfer started")
                    }
                    marker.startsWith("FileStart: ") -> {
                        currentFileName = marker.substringAfter("FileStart: ").trim()
                        fileBuffer.clear()
                        Log.d("BluetoothReceiver", "Started receiving file: $currentFileName")
                    }
                    marker.startsWith("Start: ") -> {
                        Log.d("BluetoothReceiver", "Receiving chunk for: $currentFileName")
                    }
                    marker.startsWith("packetID: ") -> {
                        val packetId = marker.substringAfter("packetID: ").trim().toInt()
                        Log.d("BluetoothReceiver", "Received packet id: $packetId")
                    }
                    marker.startsWith("checkSum: ") -> {
                        val checksum = marker.substringAfter("checkSum: ").trim()
                        Log.d("BluetoothReceiver", "Received checksum id: $checksum")
                    }
                    marker.startsWith("Chunk:") -> {
                        val chunk = marker.substringAfter("Chunk:").trim()
                        Log.d("BluetoothReceiver", "Received chunk: $chunk")
                    }
                    marker.startsWith("End: ") -> {
                        Log.d("BluetoothReceiver", "Chunk transfer ended for: $currentFileName")
                    }
                    marker.startsWith("FileEnd: ") -> {
                        currentFileName?.let { fileName ->
                            val savedFile = saveReceivedFile(fileName, fileBuffer.toString())
                            receivedFilePaths.add(savedFile)
                            Log.d("BluetoothReceiver", "File saved: ${savedFile.absolutePath}")
                            currentFileName = null
                        }
                    }
                    marker == "FINISHED\n" -> {
//                        Log.d("BluetoothReceiver", "File transfer completed")
                        sendLocationHistoryEmail()
                    }
                }
            }
        })
    }

    private fun saveToDownloads(locationData: StringBuilder, fileName: String): File {
        // Get the Downloads directory
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs() // Create the directory if it doesn't exist
        }

        // Create the file in the Downloads folder
        val file = File(downloadsDir, fileName)
        file.writeText(locationData.toString()) // Write the content
        return file
    }

    private fun updateMapWithLatestLocation() {
        val latestLocation = locationDatabaseHelper.getLatestLocation()
        latestLocation?.let { (latitude, longitude) ->
            val geoPoint = GeoPoint(latitude, longitude)
            mapView.controller.setZoom(12.0)
            mapView.controller.setCenter(geoPoint)

            val marker = Marker(mapView)
            marker.position = geoPoint
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.title = "Your Location"
            mapView.overlays.add(marker)

            updateLocationValues(latitude, longitude)
        }
    }

    private fun saveReceivedFile(fileName: String, fileContent: String): File {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs() // Ensure the directory exists
        }

        val file = File(downloadsDir, fileName)
        file.writeText(fileContent) // Save the file content
        return file
    }

    private fun sendLocationHistoryEmail() {
        val locations = locationDatabaseHelper.getAllLocations()
        if (locations.isEmpty()) {
            Toast.makeText(requireContext(), "No location history available to send.", Toast.LENGTH_SHORT).show()
            return
        }
        val locationData = StringBuilder()
        locations.forEachIndexed { index, pair ->
            //            Index,         Time,       Latitude,       Longitude
            locationData.append("${index + 1},${pair.first},${pair.second},${pair.third}\n")
        }
        locationData.insert(0, "Index,Time,Latitude,Longitude\n")

        val locationsFile = saveToDownloads(locationData, "locations.csv")
        Log.d("File", "File saved at: ${locationsFile.absolutePath}")
        val emailIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf("derakhshanpazhuhesh@gmail.com"))
            putExtra(Intent.EXTRA_SUBJECT, "Location History and Received Files")
            putExtra(Intent.EXTRA_TEXT, "Please find attached location history and received files.")

            // Collect all file URIs
            val fileUris = receivedFilePaths.mapNotNull { file ->
                context?.let {
                    FileProvider.getUriForFile(it, "${requireContext().packageName}.fileProvider", file)
                }
            }
            val locationsFileUri = context?.let {
                FileProvider.getUriForFile(it, "${requireContext().packageName}.fileProvider", locationsFile)
            }

            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(fileUris + locationsFileUri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            startActivity(Intent.createChooser(emailIntent, "Send Email"))
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No email clients installed.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun initializeBluetoothHandler() {
        val mainActivity = activity as? MainActivity
        mainActivity?.let {
            bluetoothHandler = it.bluetoothHandler
        }
    }

    @SuppressLint("SetTextI18n")
    private fun updateLocationValues(latitude: Double, longitude: Double) {
        val locationTextView = binding.locationValuesTextView
        locationTextView.text = "Latitude: $latitude\nLongitude: $longitude"
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}