package com.example.aaosfinalapp

import android.car.Car
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import android.car.VehicleGear
import android.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate

class MainActivity : AppCompatActivity() {

    /*** textView to display vehicle signals ***/

    private lateinit var txtSpeed: TextView
    private lateinit var txtGear: TextView
    private lateinit var txtFuel: TextView

    private lateinit var txtManufacturer: TextView
    private lateinit var txtModel: TextView
    private lateinit var txtModelYear: TextView

    /*** low fuel level flag ***/
    private var lowFuelAlertShown = false

    /*** variables used to coonect to Android Automotive car framework ***/
    private var car: Car? = null
    private var carPropertyManager: CarPropertyManager? = null

    companion object {
        private const val SPEED_PERMISSION =
            "android.car.permission.CAR_SPEED"

        private const val ENERGY_PERMISSION =
            "android.car.permission.CAR_ENERGY"

        private const val POWERTRAIN_PERMISSION =
            "android.car.permission.CAR_POWERTRAIN"

        private const val CAR_INFO_PERMISSION =
            "android.car.permission.CAR_INFO"

        private const val REQUEST_CAR_PERMISSIONS  = 100

        private const val LOW_FUEL_THRESHOLD_LITERS = 10.0f

    }



    private val speedCallback =
        object : CarPropertyManager.CarPropertyEventCallback {

            override fun onChangeEvent(value: CarPropertyValue<*>) {
                if (value.propertyId != VehiclePropertyIds.PERF_VEHICLE_SPEED)
                    return

                val speedMps = value.value as? Float ?: return
                val speedKmh = speedMps * 3.6f

                runOnUiThread {txtSpeed.text = "%.1f km/h".format(speedKmh)}
            }

            override fun onErrorEvent(propertyId: Int, areaId: Int ) {
                runOnUiThread { txtSpeed.setText(R.string.speed_unavailable)}
            }
        }

    /*** callback method for gear position ***/
    private val gearCallback =
        object : CarPropertyManager.CarPropertyEventCallback {

            override fun onChangeEvent(value: CarPropertyValue<*>) {
                if (value.propertyId != VehiclePropertyIds.GEAR_SELECTION) {
                    return
                }

                val gear = value.value as? Int ?: return

                val gearText = when (gear) {
                    VehicleGear.GEAR_NEUTRAL -> "N (Neutral)"
                    VehicleGear.GEAR_REVERSE -> "R (Reverse)"
                    VehicleGear.GEAR_PARK -> "P (Park)"
                    VehicleGear.GEAR_DRIVE -> "D (Drive)"
                    VehicleGear.GEAR_UNKNOWN -> "Unknown"
                    else -> "Gear: $gear"

                }

                runOnUiThread {
                    txtGear.text = gearText
                }
            }

            override fun onErrorEvent(
                propertyId: Int,
                areaId: Int
            ) {
                txtGear.text = "?"
            }
        }
    /*** callback method for fuel level ***/
    private val fuelCallback =
        object : CarPropertyManager.CarPropertyEventCallback {

            override fun onChangeEvent(value: CarPropertyValue<*>) {

                if (value.propertyId != VehiclePropertyIds.FUEL_LEVEL)
                    return

                val fuelMl = value.value as? Float ?: return

                val fuelLiters = fuelMl / 1000.0f

                runOnUiThread {
                    txtFuel.text = "%.1f L".format(fuelLiters)

                    /*** fuel alert when fuel level equal or below threshold ***/
                    if (fuelLiters <= LOW_FUEL_THRESHOLD_LITERS) {
                        showLowFuelAlert(fuelLiters)
                    } else {
                        // Allow the alert to appear again if fuel rises
                        // above the threshold and later falls below it.
                        lowFuelAlertShown = false
                    }
                }
            }

            override fun onErrorEvent(
                propertyId: Int,
                areaId: Int
            ) {
                runOnUiThread {
                    txtFuel.setText(R.string.fuel_unavailable)
                }
            }
        }

    /*** callback method for night mode vision ***/
    private val nightModeCallback =
        object : CarPropertyManager.CarPropertyEventCallback {

            override fun onChangeEvent(value: CarPropertyValue<*>) {

                if (value.propertyId != VehiclePropertyIds.NIGHT_MODE)
                    return

                val isNight = value.value as? Boolean ?: return

                runOnUiThread {

                    AppCompatDelegate.setDefaultNightMode(
                        if (isNight) {
                            AppCompatDelegate.MODE_NIGHT_YES
                        }
                        else {
                            AppCompatDelegate.MODE_NIGHT_NO
                        }
                    )
                }
            }

            override fun onErrorEvent(
                propertyId: Int,
                areaId: Int ) {
                // NIGHT_MODE error
            }
        }

    /*** implement low fuel level alert ***/
    private fun showLowFuelAlert(fuelLiters: Float) {

        // Don't repeatedly show the dialog for every VHAL update.
        if (lowFuelAlertShown)
            return

        lowFuelAlertShown = true

        AlertDialog.Builder(this)
            .setTitle("Low Fuel Warning")
            .setMessage("Fuel level is low.\n\n" +
                        "Remaining fuel: %.1f L".format(fuelLiters))
            .setIcon(android.R.drawable.ic_dialog_alert)
            .setPositiveButton("OK", null)
            .show()
    }

    /*** read vehicle information like car manufacturer, model or model year ***/
    private fun readVehicleInformation() {

        try {

            val manufacturer = carPropertyManager?.getProperty<String>(
                                VehiclePropertyIds.INFO_MAKE,
                                0)?.value

            val model = carPropertyManager?.getProperty<String>(
                        VehiclePropertyIds.INFO_MODEL,
                        0)?.value

            val modelYear = carPropertyManager?.getProperty<Int>(
                            VehiclePropertyIds.INFO_MODEL_YEAR,
                            0)?.value

            runOnUiThread {

                txtManufacturer.text = "${manufacturer ?: "Unknown"}"
                txtModel.text = "${model ?: "Unknown"}"
                txtModelYear.text = "${modelYear ?: "Unknown"}"
            }

        } catch (e: SecurityException) {

            runOnUiThread {
                txtManufacturer.text = "Permission denied"
                txtModel.text = "Permission denied"
                txtModelYear.text = "Permission denied"
            }

            e.printStackTrace()

        } catch (e: Exception) {

            runOnUiThread {
                txtManufacturer.text = "unavailable"
                txtModel.text = "unavailable"
                txtModelYear.text = "unavailable"
            }

            e.printStackTrace()
        }
    }

    /*** onCreate method ***/
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        txtSpeed = findViewById(R.id.txtSpeed)
        txtSpeed.setText(R.string.speed_default)

        txtGear = findViewById(R.id.txtGear)
        txtGear.setText(R.string.gear_default)

        txtFuel  = findViewById(R.id.txtFuel)
        txtFuel.setText(R.string.fuel_default)

        txtManufacturer = findViewById(R.id.txtCarManufacturer)
        txtManufacturer.setText(R.string.manufacturer_default)

        txtModel = findViewById(R.id.txtCarModel)
        txtModel.setText(R.string.model_default)

        txtModelYear = findViewById(R.id.txtModelYear)
        txtModelYear.setText(R.string.model_year_default)

        requestCarPermissions()
    }

    /*** request permitions for vehicle data ***/
    private fun requestCarPermissions() {

        val permissionsToRequest = mutableListOf<String>()

        /*** check if permissions are granted ***/
        if (checkSelfPermission(SPEED_PERMISSION) != PackageManager.PERMISSION_GRANTED)
            permissionsToRequest.add(SPEED_PERMISSION)

        if (checkSelfPermission(POWERTRAIN_PERMISSION) != PackageManager.PERMISSION_GRANTED)
            permissionsToRequest.add(POWERTRAIN_PERMISSION)

        if (checkSelfPermission(ENERGY_PERMISSION) != PackageManager.PERMISSION_GRANTED)
            permissionsToRequest.add(ENERGY_PERMISSION)

        if (checkSelfPermission(CAR_INFO_PERMISSION) != PackageManager.PERMISSION_GRANTED)
            permissionsToRequest.add(CAR_INFO_PERMISSION)

        /** if all needed permissions are granted call InitializeCar method else request permissions ***/
        if (permissionsToRequest.isEmpty())
            initializeCar()
        else
            requestPermissions(permissionsToRequest.toTypedArray(),
                REQUEST_CAR_PERMISSIONS)

    }

    private fun initializeCar() {


        try {

            /*** creates a connection to the Android Automotive car framework ***/
            car = Car.createCar(this)

            /*** obtains a CarPropertyManager ***/
            carPropertyManager = car?.getCarManager(Car.PROPERTY_SERVICE) as? CarPropertyManager

            if (carPropertyManager == null) {
                txtSpeed.text = "CarPropertyManager unavailable"
                return
            }

            /*** read vehicle information ***/
            readVehicleInformation()

            /*** use CarPropertyManager to access vehicle properties ***/
            /*** Speed ***/
            val speedSubscribed = carPropertyManager!!.subscribePropertyEvents(
                    VehiclePropertyIds.PERF_VEHICLE_SPEED,
                    5.0f,
                    speedCallback)

            /*** Gear ***/
            val gearSubscribed = carPropertyManager!!.subscribePropertyEvents(
                    VehiclePropertyIds.GEAR_SELECTION,
                    CarPropertyManager.SENSOR_RATE_ONCHANGE,
                    gearCallback)

            /*** Fuel ***/
            val fuelSubscribed = carPropertyManager!!.subscribePropertyEvents(
                VehiclePropertyIds.FUEL_LEVEL,
                CarPropertyManager.SENSOR_RATE_ONCHANGE,
                fuelCallback)

            /*** Night Mode ***/
            val nightModeSubscribed =
                carPropertyManager!!.subscribePropertyEvents(
                    VehiclePropertyIds.NIGHT_MODE,
                    CarPropertyManager.SENSOR_RATE_ONCHANGE,
                    nightModeCallback)

            if (!speedSubscribed)
                txtSpeed.text = "Speed subscription failed"

            if (!gearSubscribed)
                txtGear.text = "Gear subscription failed"

            if (!fuelSubscribed)
                txtFuel.text = "Fuel subscription failed"


        } catch (e: SecurityException) {

            txtSpeed.text = "Permission denied"

            txtGear.text = "Permission denied"

            txtFuel.text = "Permission denied"

            e.printStackTrace()

        } catch (e: Exception) {

            txtSpeed.text = "Car connection error"

            e.printStackTrace()
        }

    }


    override fun onRequestPermissionsResult(requestCode: Int,
                                            permissions: Array<out String>,
                                            grantResults: IntArray ) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == REQUEST_CAR_PERMISSIONS) {

            var allGranted = true

            for (result in grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false
                    break
                }
            }

            if (allGranted)
                initializeCar()
            else {
                txtSpeed.setText(R.string.speed_unavailable)
                txtFuel.setText(R.string.fuel_unavailable)
            }
        }
    }

    /*** clean up the AAOS Car API resources ***/
    override fun onDestroy() {

        carPropertyManager?.unsubscribePropertyEvents(speedCallback)

        carPropertyManager?.unsubscribePropertyEvents(gearCallback)

        carPropertyManager?.unsubscribePropertyEvents(fuelCallback)

        carPropertyManager?.unsubscribePropertyEvents(nightModeCallback)

        car?.disconnect()

        super.onDestroy()
    }
}