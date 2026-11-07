package ai.pleos.sample

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import dev.klyves.pleos.vehicle.VehicleConnection
import ai.pleos.playground.vehicle.api.model.area.DoorArea
import ai.pleos.playground.vehicle.constant.area.DoorValue

class MainActivity : Activity() {
    private var vehicle: VehicleConnection? = null
    private lateinit var status: TextView
    private lateinit var readButton: Button
    private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        val padding = (32 * density).toInt()
        status = TextView(this).apply {
            textSize = 20f
            setText(R.string.ready)
        }
        readButton = Button(this).apply {
            setText(R.string.read_door)
            setOnClickListener { readDoorPosition() }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(padding, padding, padding, padding)
            addView(TextView(context).apply {
                setText(R.string.title)
                textSize = 28f
            })
            addView(TextView(context).apply {
                setText(R.string.description)
                textSize = 18f
            })
            addView(readButton)
            addView(status)
        })

        try {
            vehicle = VehicleConnection(applicationContext)
            vehicle?.initialize()
        } catch (e: Exception) {
            showError(e)
            readButton.isEnabled = false
        }
    }

    private fun readDoorPosition() {
        val currentVehicle = vehicle ?: return
        status.setText(R.string.loading)
        readButton.isEnabled = false
        try {
            currentVehicle.api.getDoor().getCurrentDoorPosition(
                area = DoorArea(DoorValue.ROW_1_LEFT),
                onComplete = { position: Int? ->
                    runOnUiThread {
                        if (!destroyed) {
                            status.text = position?.let { getString(R.string.door_position, it) }
                                ?: getString(R.string.no_value)
                            readButton.isEnabled = true
                        }
                    }
                },
                onFailed = { error: Exception ->
                    runOnUiThread {
                        if (!destroyed) {
                            showError(error)
                            readButton.isEnabled = true
                        }
                    }
                }
            )
        } catch (e: Exception) {
            showError(e)
            readButton.isEnabled = true
        }
    }

    private fun showError(error: Exception) {
        status.text = getString(R.string.error, error.localizedMessage ?: error.javaClass.simpleName)
    }

    override fun onDestroy() {
        destroyed = true
        vehicle?.close()
        vehicle = null
        super.onDestroy()
    }
}
