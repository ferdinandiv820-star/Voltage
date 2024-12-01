package com.example.voltage.ui.slideshow

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.IntentSender
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.voltage.databinding.FragmentSlideshowBinding
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.*
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

class SlideshowFragment : Fragment() {

    private var _binding: FragmentSlideshowBinding? = null
    private val binding get() = _binding!!

    private lateinit var mapView: MapView
    private lateinit var locationOverlay: MyLocationNewOverlay
    private lateinit var fusedLocationProviderClient: FusedLocationProviderClient
    private lateinit var locationDatabaseHelper: LocationHistoryDatabaseHelper
    private var currentGeoPoint: GeoPoint? = null // To store the latest location

    private val locationHandler = Handler(Looper.getMainLooper())
    private val locationRunnable = object : Runnable {
        override fun run() {
            fetchAndStoreLocation()
            locationHandler.postDelayed(this, 10000) // Schedule next update in 10 seconds
        }
    }

    // ActivityResultLauncher for handling location settings resolution
    private val resolutionLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                checkLocationSettings()
            }
        }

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
        fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(requireContext())
        locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(requireContext()), mapView)
        locationOverlay.enableMyLocation()
        mapView.overlays.add(locationOverlay)

        // Initialize database helper
        locationDatabaseHelper = LocationHistoryDatabaseHelper(requireContext())

        // Check location permissions
        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            checkLocationSettings()
        } else {
            requestLocationPermission()
        }

        // Set up the button click listener
        binding.sendLocationButton.setOnClickListener {
            sendLocationHistoryEmail()
        }

        return root
    }

    private fun requestLocationPermission() {
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                checkLocationSettings()
            } else {
                Toast.makeText(requireContext(), "Location permission is required.", Toast.LENGTH_SHORT).show()
            }
        }.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    private fun checkLocationSettings() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
            .setWaitForAccurateLocation(false)
            .setMinUpdateIntervalMillis(1000)
            .setMaxUpdateDelayMillis(5000)
            .build()

        val builder = LocationSettingsRequest.Builder().addLocationRequest(locationRequest)
        val settingsClient = LocationServices.getSettingsClient(requireContext())

        settingsClient.checkLocationSettings(builder.build()).addOnSuccessListener {
            startLocationTracking()
        }.addOnFailureListener { exception ->
            if (exception is ResolvableApiException) {
                try {
                    resolutionLauncher.launch(
                        IntentSenderRequest.Builder(exception.resolution).build()
                    )
                } catch (e: IntentSender.SendIntentException) {
                    Toast.makeText(requireContext(), "Error resolving location settings.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun startLocationTracking() {
        locationHandler.post(locationRunnable)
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

    private fun fetchAndStoreLocation() {
        locationOverlay.runOnFirstFix {
            activity?.runOnUiThread {
                val currentLocation = locationOverlay.myLocation
                currentLocation?.let {
                    val geoPoint = GeoPoint(it.latitude, it.longitude)
                    currentGeoPoint = geoPoint
                    mapView.controller.setZoom(12.0)
                    mapView.controller.setCenter(geoPoint)

                    // Add a marker
                    val marker = Marker(mapView)
                    marker.position = geoPoint
                    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    marker.title = "مکان شما"
                    mapView.overlays.add(marker)

                    // Store the location in the database
                    locationDatabaseHelper.addLocation(it.latitude, it.longitude)
                    updateLocationValues(it.latitude, it.longitude)
                }
            }
        }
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

        // Call this function
        val file = saveToDownloads(locationData, "locations.csv")
        Log.d("File", "File saved at: ${file.absolutePath}")

        val subject = "Location History"
//        val body = "Here is the location history:\n\n$locationData"
        val body = "Here is the location history"
        val recipient = "derakhshanpazhuhesh@gmail.com"

        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            val fileUri = context?.let {
                FileProvider.getUriForFile(
                    it,
                    "${requireContext().packageName}.fileProvider",
                    file
                )
            }
            putExtra(Intent.EXTRA_STREAM, fileUri)

            // Grant temporary read permissions to the email app
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            startActivity(Intent.createChooser(emailIntent, "Send Email"))
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No email clients installed.", Toast.LENGTH_SHORT).show()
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
        locationHandler.removeCallbacks(locationRunnable)
        _binding = null
    }
}