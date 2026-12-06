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
        preview = findViewById(R.id.avPreview)

        etName.setText(person.name)
        etNumbers.setText(person.numbers)
        etAppName.setText(person.appName)
        if (person.style == 1) rbFemale.isChecked = true else rbMale.isChecked = true
        if (person.face == 0) rbPhoto.isChecked = true else rbDrawn.isChecked = true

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

        preview.charH = Util.dp(this, 185f)
        preview.standStill = true
        preview.talking = true
        preview.showBubble = false
        preview.bodyColor = Prefs.bodyColor(this)

        findViewById<android.widget.RadioGroup>(R.id.rgStyle).setOnCheckedChangeListener { _, _ ->
            person.style = if (rbFemale.isChecked) 1 else 0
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

    private fun refreshPreview() {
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
        preview.refreshSkin()
        preview.invalidate()
    }
}
