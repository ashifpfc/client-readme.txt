package com.ashif.calleravatar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private lateinit var swMaster: SwitchMaterial
    private lateinit var swPos: SwitchMaterial
    private lateinit var llPeople: LinearLayout
    private var binding = false

    private val needPerms = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<TextView>(R.id.tvVersion).text =
            "Version " + BuildConfig.VERSION_NAME + "  |  3D party on every call"

        swMaster = findViewById(R.id.swMaster)
        swPos = findViewById(R.id.swPos)
        llPeople = findViewById(R.id.llPeople)

        swMaster.setOnCheckedChangeListener { _, on ->
            if (binding) return@setOnCheckedChangeListener
            if (on && !Settings.canDrawOverlays(this)) {
                swMaster.isChecked = false
                toast("First allow display over other apps")
                askOverlay()
                return@setOnCheckedChangeListener
            }
            Prefs.setBool(this, Prefs.ENABLED, on)
            val i = Intent(this, AvatarService::class.java)
            if (on) {
                startForegroundService(i)
            } else {
                i.action = AvatarService.A_STOP
                startService(i)
            }
        }

        swPos.setOnCheckedChangeListener { _, on ->
            if (binding) return@setOnCheckedChangeListener
            if (!AvatarService.running) {
                swPos.isChecked = false
                toast("Switch Avatar ON first")
                return@setOnCheckedChangeListener
            }
            val i = Intent(this, AvatarService::class.java)
            i.action = if (on) AvatarService.A_POS_ON else AvatarService.A_POS_OFF
            startService(i)
        }

        findViewById<Button>(R.id.btnPermOverlay).setOnClickListener { askOverlay() }
        findViewById<Button>(R.id.btnPermPhone).setOnClickListener {
            androidx.core.app.ActivityCompat.requestPermissions(this, needPerms, 11)
        }
        findViewById<Button>(R.id.btnPermNotif).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e: Exception) {
                toast("Open Settings > Notification access manually")
            }
        }

        bindSwitch(R.id.swAuto, Prefs.AUTO, true)
        bindSwitch(R.id.swShow, Prefs.SHOW, true)
        bindSwitch(R.id.swControls, Prefs.CONTROLS, true)
        bindSwitch(R.id.swWa, Prefs.WATCH_WA, true)
        bindSwitch(R.id.swImo, Prefs.WATCH_IMO, true)
        bindSwitch(R.id.swBubble, Prefs.BUBBLE, true)
        bindSwitch(R.id.swSpeak, Prefs.SPEAK, false)

        bindSlider(R.id.sSize, R.id.lbSize, Prefs.SIZE, 180, "Avatar height", " dp")
        bindSlider(R.id.sSpeed, R.id.lbSpeed, Prefs.SPEED, 45, "Walking speed", "")
        bindSlider(R.id.sBottom, R.id.lbBottom, Prefs.BOTTOM, 26, "Height from bottom", " %")
        bindSlider(R.id.sLeft, R.id.lbLeft, Prefs.LEFT, 3, "Distance from left", " %")
        bindSlider(R.id.sWidth, R.id.lbWidth, Prefs.WIDTH, 62, "Walking area width", " %")

        val sp = findViewById<Spinner>(R.id.spColor)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Prefs.COLOR_NAMES)
        sp.setSelection(Prefs.getInt(this, Prefs.COLOR, 0))
        sp.setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(pv: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (!binding) Prefs.setInt(this@MainActivity, Prefs.COLOR, pos)
            }
            override fun onNothingSelected(pv: android.widget.AdapterView<*>?) {}
        })

        findViewById<Button>(R.id.btnTest).setOnClickListener {
            testAvatar(Store.all(this).firstOrNull()?.id)
        }
        findViewById<Button>(R.id.btnAdd).setOnClickListener {
            startActivity(Intent(this, PersonEditActivity::class.java))
        }
    }

    private fun bindSwitch(id: Int, key: String, def: Boolean) {
        val sw = findViewById<SwitchMaterial>(id)
        sw.isChecked = Prefs.getBool(this, key, def)
        sw.setOnCheckedChangeListener { _, v -> if (!binding) Prefs.setBool(this, key, v) }
    }

    private fun bindSlider(id: Int, labelId: Int, key: String, def: Int, title: String, unit: String) {
        val s = findViewById<Slider>(id)
        val lb = findViewById<TextView>(labelId)
        var v = Prefs.getInt(this, key, def).toFloat()
        val step = if (s.stepSize > 0f) s.stepSize else 1f
        v = s.valueFrom + Math.round((v - s.valueFrom) / step) * step
        if (v < s.valueFrom) v = s.valueFrom
        if (v > s.valueTo) v = s.valueTo
        s.value = v
        lb.text = title + ": " + v.toInt() + unit
        s.addOnChangeListener { _, value, _ ->
            lb.text = title + ": " + value.toInt() + unit
            if (!binding) Prefs.setInt(this, key, value.toInt())
        }
    }

    private fun testAvatar(id: String?) {
        if (!Settings.canDrawOverlays(this)) {
            toast("First allow display over other apps")
            askOverlay()
            return
        }
        if (!AvatarService.running) {
            Prefs.setBool(this, Prefs.ENABLED, true)
            startForegroundService(Intent(this, AvatarService::class.java))
        }
        val i = Intent(this, AvatarService::class.java)
        i.action = AvatarService.A_TEST
        i.putExtra(AvatarService.EX_ID, id)
        startService(i)
        toast("Avatar shown for 60 seconds")
        moveTaskToBack(true)
    }

    private fun askOverlay() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + packageName)
                )
            )
        } catch (e: Exception) {
            toast("Open Settings > Display over other apps")
        }
    }

    private fun phoneOk(): Boolean {
        for (p in needPerms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED)
                return false
        }
        return true
    }

    private fun notifOk(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    override fun onResume() {
        super.onResume()
        binding = true
        swMaster.isChecked = AvatarService.running
        swPos.isChecked = false
        findViewById<TextView>(R.id.tvPermOverlay).text =
            mark(Settings.canDrawOverlays(this)) + " Display over other apps"
        findViewById<TextView>(R.id.tvPermPhone).text =
            mark(phoneOk()) + " Phone state, call log and contacts"
        findViewById<TextView>(R.id.tvPermNotif).text =
            mark(notifOk()) + " Notification access (needed for WhatsApp and IMO)"
        binding = false
        fillPeople()
    }

    private fun mark(ok: Boolean) = if (ok) "GRANTED -" else "NOT GRANTED -"

    private fun fillPeople() {
        llPeople.removeAllViews()
        val list = Store.all(this)
        if (list.isEmpty()) {
            val t = TextView(this)
            t.text = "No person added yet. Add a person and choose their photo."
            t.textSize = 13f
            llPeople.addView(t)
            return
        }
        val inf = LayoutInflater.from(this)
        for (p in list) {
            val row = inf.inflate(R.layout.item_person, llPeople, false)
            row.findViewById<TextView>(R.id.tvName).text =
                p.name + (if (p.style == 1) "  (female)" else "")
            val sub = StringBuilder()
            if (p.numbers.isNotBlank()) sub.append(p.numbers)
            if (AutoLook.applies(this, p)) {
                if (sub.isNotEmpty()) sub.append("  -  ")
                sub.append("new character every call")
            } else if (p.body == 2) {
                Look.fix(p)
                val f = p.style == 1
                if (sub.isNotEmpty()) sub.append("  -  ")
                sub.append(Look.people(f).first { it.first == p.model3d }.second)
                sub.append(", ").append(Look.wear(f).first { it.first == p.outfit }.second)
            } else if (p.photo == null) {
                if (sub.isNotEmpty()) sub.append("  -  ")
                sub.append("no photo")
            }
            row.findViewById<TextView>(R.id.tvSub).text = sub.toString()
            val iv = row.findViewById<ImageView>(R.id.ivFace)
            val bmp = Util.loadPhoto(this, p.photo)
            if (bmp != null) iv.setImageBitmap(bmp) else iv.setBackgroundColor(0x33000000)
            row.findViewById<Button>(R.id.btnEdit).setOnClickListener {
                val i = Intent(this, PersonEditActivity::class.java)
                i.putExtra("id", p.id)
                startActivity(i)
            }
            row.findViewById<Button>(R.id.btnPreview).setOnClickListener { testAvatar(p.id) }
            llPeople.addView(row)
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
