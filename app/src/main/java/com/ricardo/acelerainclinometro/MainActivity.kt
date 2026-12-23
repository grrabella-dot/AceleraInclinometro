package com.ricardo.acelerainclinometro

import android.app.Activity
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

class MainActivity : Activity(), SensorEventListener {
 private lateinit var sm: SensorManager
 private var accel: Sensor? = null
 private var gravSensor: Sensor? = null
 private var linSensor: Sensor? = null
 private val a = FloatArray(3)
 private val g = FloatArray(3)
 private val lin = FloatArray(3)
 private var hasA = false
 private var hasG = false
 private var hasL = false
 private var paused = false
 private var recording = false
 private var railway = false
 private var zeroPitch = 0.0
 private var zeroRoll = 0.0
 private var pitch = 0.0
 private var roll = 0.0
 private var lastSampleNs = 0L
 private var lastUiNs = 0L
 private var firstNs = 0L
 private val maxA = DoubleArray(4)
 private val maxTilt = DoubleArray(2)
 private val rows = ArrayList<String>()
 private lateinit var state: TextView
 private lateinit var values: TextView
 private lateinit var tilts: TextView
 private lateinit var counts: TextView
 private lateinit var graphA: GraphView
 private lateinit var graphT: GraphView
 private lateinit var pauseBtn: Button
 private lateinit var recBtn: Button
 private lateinit var railBtn: Button
 private val namesNormal = arrayOf("X", "Y", "Z")
 private val namesRail = arrayOf("Lateral X", "Longitudinal Y", "Vertical Z")

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  sm = getSystemService(SENSOR_SERVICE) as SensorManager
  accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  gravSensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
  linSensor = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
  val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,32) }
  fun text(s:String, size:Float): TextView = TextView(this).apply { text=s; textSize=size; setPadding(0,8,0,8); root.addView(this) }
  fun button(s:String, click:()->Unit): Button = Button(this).apply { text=s; setOnClickListener { click() }; root.addView(this) }
  text("Acelera e Inclina 2.0", 25f)
  state = text("Inicializando…", 15f)
  values = text("Aceleraciones: esperando sensores", 17f)
  graphA = GraphView(this, arrayOf("X", "Y", "Z", "Total"), intArrayOf(Color.rgb(24,110,200),Color.rgb(220,90,30),Color.rgb(30,150,85),Color.rgb(125,70,165)))
  root.addView(graphA, LinearLayout.LayoutParams(-1, 350))
  tilts = text("Inclinaciones: esperando sensores", 17f)
  graphT = GraphView(this, arrayOf("Cabeceo", "Balanceo"), intArrayOf(Color.rgb(24,110,200),Color.rgb(220,90,30)))
  root.addView(graphT, LinearLayout.LayoutParams(-1, 350))
  counts = text("Registro: 0 muestras", 14f)
  pauseBtn = button("Pausar medición") { paused=!paused; pauseBtn.text=if(paused) "Reanudar medición" else "Pausar medición"; if(paused) sm.unregisterListener(this) else register(); updateState() }
  button("Poner inclinaciones a cero") { zeroPitch=pitch; zeroRoll=roll; maxTilt.fill(0.0); graphT.clear(); render() }
  button("Reiniciar máximos y gráficas") { maxA.fill(0.0); maxTilt.fill(0.0); graphA.clear(); graphT.clear(); render() }
  railBtn = button("Activar modo ferroviario") { railway=!railway; railBtn.text=if(railway) "Desactivar modo ferroviario" else "Activar modo ferroviario"; render() }
  recBtn = button("Iniciar grabación") { recording=!recording; recBtn.text=if(recording) "Detener grabación" else "Iniciar grabación"; updateState() }
  button("Exportar CSV (compatible con Excel)") { exportCsv() }
  text("Gráficas: últimos 30 segundos aprox. Cada eje muestra valor instantáneo y máximo absoluto desde el último reinicio. El registro CSV se conserva en memoria hasta cerrar la aplicación (máximo 100.000 muestras).", 13f)
  text("Modo ferroviario: colocar el móvil plano, pantalla hacia arriba, borde superior hacia la cabina. X = lateral, Y = longitudinal, Z = vertical. Los signos siguen los ejes del teléfono. Fijar firmemente el móvil; la orientación no se corrige automáticamente.", 13f)
  text("Nota: la aceleración lineal excluye la gravedad (sensor dedicado o estimación). Inclinación fiable principalmente en reposo o movimiento suave. No es instrumentación certificada.", 13f)
  setContentView(ScrollView(this).apply { addView(root) })
  if(accel==null) { state.text="Este dispositivo no tiene acelerómetro"; pauseBtn.isEnabled=false; recBtn.isEnabled=false }
 }
 override fun onResume() { super.onResume(); if(!paused && accel!=null) register() }
 override fun onPause() { sm.unregisterListener(this); super.onPause() }
 private fun register() { sm.unregisterListener(this); accel?.let { sm.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME) }; gravSensor?.let { sm.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME) }; linSensor?.let { sm.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME) }; updateState() }
 private fun updateState() { state.text = (if(paused) "En pausa" else "Midiendo") + (if(recording) " | Grabando" else "") + (if(railway) " | Ferroviario" else "") }
 override fun onAccuracyChanged(sensor:Sensor?, accuracy:Int) {}
 override fun onSensorChanged(event:SensorEvent) {
  when(event.sensor.type) {
   Sensor.TYPE_ACCELEROMETER -> { for(i in 0..2) { a[i]=event.values[i]; if(gravSensor==null) g[i]=if(!hasG) a[i] else 0.92f*g[i]+0.08f*a[i] }; hasA=true; if(gravSensor==null) hasG=true }
   Sensor.TYPE_GRAVITY -> { for(i in 0..2) g[i]=event.values[i]; hasG=true }
   Sensor.TYPE_LINEAR_ACCELERATION -> { for(i in 0..2) lin[i]=event.values[i]; hasL=true }
  }
  if(!hasA || !hasG || event.timestamp-lastSampleNs<50_000_000L) return
  lastSampleNs=event.timestamp
  if(firstNs==0L) firstNs=event.timestamp
  val x=if(hasL) lin[0].toDouble() else (a[0]-g[0]).toDouble()
  val y=if(hasL) lin[1].toDouble() else (a[1]-g[1]).toDouble()
  val z=if(hasL) lin[2].toDouble() else (a[2]-g[2]).toDouble()
  val total=sqrt(x*x+y*y+z*z)
  val aa=doubleArrayOf(x,y,z,total)
  pitch=Math.toDegrees(atan2(-g[1].toDouble(),sqrt((g[0]*g[0]+g[2]*g[2]).toDouble())))
  roll=Math.toDegrees(atan2(g[0].toDouble(),g[2].toDouble()))
  val tt=doubleArrayOf(pitch-zeroPitch,roll-zeroRoll)
  for(i in aa.indices) maxA[i]=max(maxA[i],abs(aa[i]))
  for(i in tt.indices) maxTilt[i]=max(maxTilt[i],abs(tt[i]))
  graphA.add(aa); graphT.add(tt)
  if(recording && rows.size<100000) {
   val elapsed=(event.timestamp-firstNs)/1e9
   rows.add(listOf(fmtCsv(elapsed),fmtCsv(x),fmtCsv(y),fmtCsv(z),fmtCsv(total),fmtCsv(tt[0]),fmtCsv(tt[1]),if(railway) "ferroviario" else "normal").joinToString(","))
   if(rows.size==100000) { recording=false; recBtn.text="Iniciar grabación"; Toast.makeText(this,"Límite de registro alcanzado. Exporta CSV.",Toast.LENGTH_LONG).show() }
  }
  if(event.timestamp-lastUiNs>=100_000_000L) { lastUiNs=event.timestamp; render(aa,tt) }
 }
 private fun fmt(v:Double)=String.format(Locale.getDefault(),"%.2f",v)
 private fun fmtCsv(v:Double)=String.format(Locale.US,"%.5f",v)
 private fun render(aa:DoubleArray?=null,tt:DoubleArray?=null) {
  val aNow=aa?:graphA.latest()?:doubleArrayOf(0.0,0.0,0.0,0.0)
  val tNow=tt?:graphT.latest()?:doubleArrayOf(0.0,0.0)
  val names=if(railway) namesRail else namesNormal
  values.text="ACELERACIÓN LINEAL (m/s²)\n" + (0..2).joinToString("\n") { "${names[it]}: ${fmt(aNow[it])}  | Máx. abs.: ${fmt(maxA[it])}" } + "\nTotal: ${fmt(aNow[3])}  | Máx.: ${fmt(maxA[3])}"
  tilts.text="INCLINACIÓN (°)\nCabeceo: ${fmt(tNow[0])}  | Máx. abs.: ${fmt(maxTilt[0])}\nBalanceo: ${fmt(tNow[1])}  | Máx. abs.: ${fmt(maxTilt[1])}"
  counts.text="Registro: ${rows.size} muestras" + (if(recording) " (grabando)" else "")
 }
 private fun exportCsv() {
  if(rows.isEmpty()) { Toast.makeText(this,"Primero graba algunas muestras",Toast.LENGTH_SHORT).show(); return }
  val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="text/csv"; putExtra(Intent.EXTRA_TITLE,"mediciones_${System.currentTimeMillis()}.csv") }
  startActivityForResult(intent,100)
 }
 @Deprecated("Used for document picker result")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=100 || resultCode!=RESULT_OK) return
  val uri=data?.data?:return
  try {
   contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { out ->
    out.write("tiempo_s,acel_x_m_s2,acel_y_m_s2,acel_z_m_s2,acel_total_m_s2,cabeceo_deg,balanceo_deg,modo\n")
    for(row in rows) { out.write(row); out.newLine() }
   } ?: error("No se pudo abrir el archivo")
   Toast.makeText(this,"CSV exportado (${rows.size} muestras)",Toast.LENGTH_LONG).show()
  } catch(e:Exception) { Toast.makeText(this,"Error al guardar: ${e.message}",Toast.LENGTH_LONG).show() }
 }
}

class GraphView(context:android.content.Context, private val labels:Array<String>, private val colors:IntArray): View(context) {
 private val traces=Array(labels.size) { ArrayDeque<Double>() }
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val limit=600
 fun clear() { traces.forEach { it.clear() }; invalidate() }
 fun add(values:DoubleArray) { for(i in traces.indices) { if(traces[i].size>=limit) traces[i].removeFirst(); traces[i].addLast(values[i]) }; invalidate() }
 fun latest():DoubleArray?=if(traces[0].isEmpty()) null else DoubleArray(traces.size) { traces[it].last() }
 override fun onDraw(canvas:Canvas) {
  super.onDraw(canvas)
  val w=width.toFloat(); val h=height.toFloat()
  canvas.drawColor(Color.rgb(250,250,250))
  val left=54f; val right=w-12f; val top=38f; val bottom=h-35f
  if(right<=left || bottom<=top) return
  var range=1.0
  for(t in traces) for(v in t) if(v.isFinite()) range=max(range,abs(v))
  range*=1.15
  paint.color=Color.LTGRAY; paint.strokeWidth=1f
  for(k in 0..4) { val y=top+(bottom-top)*k/4f; canvas.drawLine(left,y,right,y,paint) }
  paint.color=Color.DKGRAY; paint.textSize=24f
  canvas.drawText(String.format(Locale.US,"%.1f",range),2f,top+8f,paint)
  canvas.drawText("0",20f,(top+bottom)/2f,paint)
  canvas.drawText(String.format(Locale.US,"%.1f",-range),2f,bottom,paint)
  var legendX=left
  for(i in traces.indices) {
   paint.color=colors[i]; paint.strokeWidth=3f; paint.style=Paint.Style.STROKE
   val data=traces[i].toList()
   for(j in 1 until data.size) {
    val x1=left+(right-left)*(j-1)/(limit-1).toFloat()
    val x2=left+(right-left)*j/(limit-1).toFloat()
    val y1=(top+(bottom-top)*(0.5-data[j-1]/(2*range))).toFloat()
    val y2=(top+(bottom-top)*(0.5-data[j]/(2*range))).toFloat()
    canvas.drawLine(x1,y1,x2,y2,paint)
   }
   paint.style=Paint.Style.FILL; paint.textSize=20f
   canvas.drawText(labels[i],legendX,23f,paint)
   legendX+=paint.measureText(labels[i])+17f
  }
  paint.color=Color.DKGRAY; paint.textSize=20f
  canvas.drawText("Ventana ~30 s",left,bottom+27f,paint)
 }
}
