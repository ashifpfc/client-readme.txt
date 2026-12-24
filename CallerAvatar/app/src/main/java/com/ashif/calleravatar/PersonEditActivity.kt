package com.ashif.calleravatar

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ArrayAdapter
import android.widget.RadioButton
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.slider.Slider

class PersonEditActivity : AppCompatActivity() {

    private var person = Person()
    private var isNew = true
    private lateinit var preview: AvatarView
    private lateinit var etName: EditText
    private lateinit var etNumbers: EditText
    private lateinit var etAppName: EditText
    private lateinit var rbMale: RadioButton
    private lateinit var rbFemale: RadioButton
    private lateinit var rbDrawn: RadioButton
    private lateinit var rbPhoto: RadioButton
    private lateinit var rbDrawnBody: RadioButton
    private lateinit var rbPhotoBody: RadioButton
    private lateinit var rb3d: RadioButton
    private lateinit var real: Avatar3DView
    private var rig: Rig? = null
    private var shown = ""

    private val pickPhoto = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val name = Util.importPhoto(this, contentResolver, uri, person.id)
        if (name == null) {
            Toast.makeText(this, "Could not read that photo", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }
        person.photo = name
        person.face = 0
        rbPhoto.isChecked = true
        refreshPreview()
    }

    private val pickBody = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        Toast.makeText(this, "Reading picture...", Toast.LENGTH_SHORT).show()
        val name = Util.importFullPhoto(this, contentResolver, uri, person.id)
        if (name == null) {
            Toast.makeText(this, "Could not read that picture", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }
        person.bodyPhoto = name
        person.body = 1
        rbPhotoBody.isChecked = true
        val bmp = Util.loadPhoto(this, name)
        rig = if (bmp != null) AutoRig.detect(bmp) else null
        person.rigJson = rig?.toJson()?.toString()
        pushRigToSliders()
        refreshPreview()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_person)

        val id = intent.getStringExtra("id")
        val existing = Store.byId(this, id)
        if (existing != null) {
            person = existing
            isNew = false
        }

        etName = findViewById(R.id.etName)
        etNumbers = findViewById(R.id.etNumbers)
        etAppName = findViewById(R.id.etAppName)
        rbMale = findViewById(R.id.rbMale)
        rbFemale = findViewById(R.id.rbFemale)
        rbDrawn = findViewById(R.id.rbDrawn)
        rbPhoto = findViewById(R.id.rbPhoto)
        rbDrawnBody = findViewById(R.id.rbDrawnBody)
        rbPhotoBody = findViewById(R.id.rbPhotoBody)
        preview = findViewById(R.id.avPreview)
        rb3d = findViewById(R.id.rb3d)
        real = findViewById(R.id.av3d)

        etName.setText(person.name)
        etNumbers.setText(person.numbers)
        etAppName.setText(person.appName)
        if (person.style == 1) rbFemale.isChecked = true else rbMale.isChecked = true
        if (person.face == 0) rbPhoto.isChecked = true else rbDrawn.isChecked = true
        Look.fix(person)
        when (person.body) {
            2 -> rb3d.isChecked = true
            1 -> rbPhotoBody.isChecked = true
            else -> rbDrawnBody.isChecked = true
        }
        rig = Rig.fromJson(person.rigJson)

        findViewById<android.widget.RadioGroup>(R.id.rgBody).setOnCheckedChangeListener { _, _ ->
            person.body = bodyChoice()
            refreshPreview()
        }
        findViewById<Button>(R.id.btnBody).setOnClickListener {
            pickBody.launch(arrayOf("image/*"))
        }
        rigSlider(R.id.sRNeck, R.id.lbRNeck, "Neck line") { r, v -> r.neck = v }
        rigSlider(R.id.sRShld, R.id.lbRShld, "Shoulder line") { r, v -> r.shoulder = v }
        rigSlider(R.id.sRWaist, R.id.lbRWaist, "Waist line") { r, v -> r.waist = v }
        rigSlider(R.id.sRCrotch, R.id.lbRCrotch, "Hip line") { r, v -> r.crotch = v }
        rigSlider(R.id.sRKnee, R.id.lbRKnee, "Knee line") { r, v -> r.knee = v }
        rigSlider(R.id.sRMth, R.id.lbRMth, "Mouth line") { r, v -> r.mouth = v }
        pushRigToSliders()

        val spTone = findViewById<Spinner>(R.id.spTone)
        spTone.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Prefs.TONE_NAMES
        )
        spTone.setSelection(if (person.tone in Prefs.TONES.indices) person.tone else 1)
        spTone.setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                pv: android.widget.AdapterView<*>?, v: android.view.View?, pos: Int, id: Long
            ) {
                person.tone = pos
                refreshPreview()
            }

            override fun onNothingSelected(pv: android.widget.AdapterView<*>?) {}
        })

        real.onFail = {
            real.visibility = android.view.View.GONE
            preview.visibility = android.view.View.VISIBLE
            Toast.makeText(this, "This phone cannot show 3D. The simple figure will be used.", Toast.LENGTH_LONG).show()
        }
        val fx = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.swFixed)
        fx.isChecked = person.fixed
        fx.setOnCheckedChangeListener { _, on -> person.fixed = on }
        pick(R.id.spWear, Look.WEAR_COLORS, person.wearColor) { person.wearColor = it }
        pick(R.id.spHair, Look.HAIR_COLORS, person.hairColor) { person.hairColor = it }
        pick(R.id.spEntry, Look.ENTRY, person.entry) { person.entry = it; real.playEntry(person) }
        pick(R.id.spGreet, Look.GREET, person.greet) { person.greet = it; real.playEntry(person) }
        pick(R.id.spDuring, Look.DURING, person.during) { person.during = it; real.playEntry(person) }
        pick(R.id.spBye, Look.BYE, person.bye) { person.bye = it; real.playBye(person) }
        findViewById<Button>(R.id.btnEntry).setOnClickListener { real.playEntry(person) }
        findViewById<Button>(R.id.btnBye).setOnClickListener { real.playBye(person) }
        fillLooks()

        preview.charH = Util.dp(this, 220f)
        preview.standStill = true
        preview.talking = true
        preview.showBubble = false
        preview.bodyColor = Prefs.bodyColor(this)

        findViewById<android.widget.RadioGroup>(R.id.rgStyle).setOnCheckedChangeListener { _, _ ->
            person.style = if (rbFemale.isChecked) 1 else 0
            Look.fix(person)
            fillLooks()
            refreshPreview()
        }

        findViewById<android.widget.RadioGroup>(R.id.rgFace).setOnCheckedChangeListener { _, _ ->
            person.face = if (rbPhoto.isChecked) 0 else 1
            refreshPreview()
        }

        findViewById<Button>(R.id.btnPhoto).setOnClickListener {
            pickPhoto.launch(arrayOf("image/*"))
        }

        slider(R.id.sZoom, R.id.lbZoom, (person.zoom * 100f), "Face zoom") {
            person.zoom = it / 100f
        }
        slider(R.id.sX, R.id.lbX, (person.offX * 100f), "Face left-right") {
            person.offX = it / 100f
        }
        slider(R.id.sY, R.id.lbY, (person.offY * 100f), "Face up-down") {
            person.offY = it / 100f
        }
        slider(R.id.sEye, R.id.lbEye, (person.eyeLine * 100f), "Eye line (for blinking)") {
            person.eyeLine = it / 100f
        }
        slider(R.id.sMouth, R.id.lbMouth, (person.mouthLine * 100f), "Mouth line (for talking)") {
            person.mouthLine = it / 100f
        }

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            person.name = etName.text.toString().trim()
            person.numbers = etNumbers.text.toString().trim()
            person.appName = etAppName.text.toString().trim()
            person.style = if (rbFemale.isChecked) 1 else 0
            person.face = if (rbPhoto.isChecked) 0 else 1
            person.body = bodyChoice()
            Look.fix(person)
            person.rigJson = rig?.toJson()?.toString()
            if (person.name.isEmpty()) {
                Toast.makeText(this, "Please type a name", Toast.LENGTH_SHORT).show()
            } else {
                Store.put(this, person)
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        findViewById<Button>(R.id.btnDelete).setOnClickListener {
            if (!isNew) Store.remove(this, person.id)
            finish()
        }

        refreshPreview()
    }

    private fun bodyChoice() = if (rb3d.isChecked) 2 else if (rbPhotoBody.isChecked) 1 else 0

    private fun fillLooks() {
        val f = person.style == 1
        pick(R.id.spModel, Look.people(f), person.model3d) { person.model3d = it }
        pick(R.id.spOutfit, Look.wear(f), person.outfit) { person.outfit = it }
    }

    private fun pick(id: Int, list: Array<Pair<String, String>>, now: String, set: (String) -> Unit) {
        val sp = findViewById<Spinner>(id)
        sp.onItemSelectedListener = null
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, list.map { it.second })
        sp.setSelection(list.indexOfFirst { it.first == now }.coerceAtLeast(0), false)
        sp.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                pv: android.widget.AdapterView<*>?, v: android.view.View?, pos: Int, rowId: Long
            ) {
                set(list[pos].first)
                refreshPreview()
            }

            override fun onNothingSelected(pv: android.widget.AdapterView<*>?) {}
        }
    }

    /** Only reloads the 3D figure when the character or clothes change; colours change live. */
    private fun refresh3d() {
        val key = person.model3d + person.outfit
        if (key == shown) {
            real.setTone(person.tone)
            real.setWearColor(person.wearColor)
            real.setHairColor(person.hairColor)
        } else {
            shown = key
            real.show(person, null, true, false, 45, 0.88f)
        }
    }

    override fun onDestroy() {
        real.release()
        super.onDestroy()
    }

    private fun slider(id: Int, labelId: Int, start: Float, title: String, set: (Float) -> Unit) {
        val s = findViewById<Slider>(id)
        val lb = findViewById<TextView>(labelId)
        var v = start
        val step = if (s.stepSize > 0f) s.stepSize else 1f
        v = s.valueFrom + Math.round((v - s.valueFrom) / step) * step
        if (v < s.valueFrom) v = s.valueFrom
        if (v > s.valueTo) v = s.valueTo
        s.value = v
        lb.text = title + ": " + v.toInt()
        s.addOnChangeListener { _, value, _ ->
            lb.text = title + ": " + value.toInt()
            set(value)
            refreshPreview()
        }
    }

    private val rigSetters = HashMap<Int, (Rig) -> Float>()

    private fun rigSlider(id: Int, labelId: Int, title: String, set: (Rig, Float) -> Unit) {
        val sl = findViewById<Slider>(id)
        val lb = findViewById<TextView>(labelId)
        sl.addOnChangeListener { _, value, fromUser ->
            lb.text = title + ": " + value.toInt() + " %"
            if (fromUser) {
                val r = rig
                if (r != null) {
                    set(r, value / 100f)
                    person.rigJson = r.toJson().toString()
                    refreshPreview()
                }
            }
        }
    }

    private fun setSl(id: Int, v: Float) {
        val sl = findViewById<Slider>(id)
        var x = v * 100f
        if (x < sl.valueFrom) x = sl.valueFrom
        if (x > sl.valueTo) x = sl.valueTo
        sl.value = x
    }

    private fun pushRigToSliders() {
        val r = rig ?: return
        setSl(R.id.sRNeck, r.neck)
        setSl(R.id.sRShld, r.shoulder)
        setSl(R.id.sRWaist, r.waist)
        setSl(R.id.sRCrotch, r.crotch)
        setSl(R.id.sRKnee, r.knee)
        setSl(R.id.sRMth, r.mouth)
    }

    private fun refreshPreview() {
        val gone = android.view.View.GONE
        val vis = android.view.View.VISIBLE
        val is3d = person.body == 2
        findViewById<android.view.View>(R.id.box3d).visibility = if (is3d) vis else gone
        findViewById<android.view.View>(R.id.boxFlat).visibility = if (is3d) gone else vis
        real.visibility = if (is3d) vis else gone
        preview.visibility = if (is3d) gone else vis
        if (is3d) {
            refresh3d()
            return
        }
        preview.head = Util.loadPhoto(this, person.photo)
        preview.initials = Util.initials(etName.text.toString())
        preview.zoom = person.zoom
        preview.offX = person.offX
        preview.offY = person.offY
        preview.eyeLine = person.eyeLine
        preview.mouthLine = person.mouthLine
        preview.style = person.style
        preview.faceMode = person.face
        preview.tone = person.tone
        if (person.body == 1 && person.bodyPhoto != null) {
            val bmp = Util.loadPhoto(this, person.bodyPhoto)
            if (rig == null && bmp != null) {
                rig = AutoRig.detect(bmp)
                person.rigJson = rig?.toJson()?.toString()
                pushRigToSliders()
            }
            preview.rig = rig
            preview.photo = bmp
            findViewById<TextView>(R.id.tvRig).text =
                "Picture loaded. If the cut lines look wrong, move the sliders below."
        } else {
            preview.rig = null
            preview.photo = null
        }
        preview.refreshSkin()
        preview.invalidate()
    }
}
