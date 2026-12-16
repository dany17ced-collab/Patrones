package com.amuli.studiocad.ui

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.Defaults
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max

/** OpenGL ES 2.0 viewer for bundled OBJ child fitting mannequins. */
class Mannequin3DView(context: Context) : GLSurfaceView(context) {
    private val mannequinRenderer = Mannequin3DRenderer(context)
    private var requestedModel = ""
    private var previousX = 0f
    private var previousY = 0f
    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                mannequinRenderer.zoomBy(detector.scaleFactor)
                requestRender()
                return true
            }
        })

    init {
        setEGLContextClientVersion(2)
        setRenderer(mannequinRenderer)
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        preserveEGLContextOnPause = true
    }

    fun setModel(assetPath: String) {
        if (requestedModel == assetPath) return
        requestedModel = assetPath
        queueEvent { mannequinRenderer.setModel(assetPath) }
        requestRender()
    }

    fun resetCamera() {
        queueEvent { mannequinRenderer.resetCamera() }
        requestRender()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                previousX = event.x
                previousY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                    val dx = event.x - previousX
                    val dy = event.y - previousY
                    mannequinRenderer.orbit(dx * 0.65f, dy * 0.35f)
                    requestRender()
                }
                previousX = event.x
                previousY = event.y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }
}

private data class ObjMesh(
    val vertices: FloatBuffer,
    val indices: ShortBuffer,
    val indexCount: Int,
    val height: Float
)

private class Mannequin3DRenderer(private val context: Context) : GLSurfaceView.Renderer {
    @Volatile private var assetPath = "mannequin3d/nino_talla_8.obj"
    private var loadedPath = ""
    private var mesh: ObjMesh? = null
    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var projection = FloatArray(16)
    private var view = FloatArray(16)
    private var model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val viewModel = FloatArray(16)
    @Volatile private var rotationY = -12f
    @Volatile private var rotationX = 2f
    @Volatile private var zoom = 1f
    private var viewportWidth = 1
    private var viewportHeight = 1

    fun setModel(path: String) {
        if (assetPath != path) {
            assetPath = path
            mesh = null
            loadedPath = ""
        }
    }

    fun orbit(dx: Float, dy: Float) {
        rotationY = (rotationY + dx) % 360f
        rotationX = (rotationX + dy).coerceIn(-22f, 22f)
    }

    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(0.72f, 1.65f)
    }

    fun resetCamera() {
        rotationY = -12f
        rotationX = 2f
        zoom = 1f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.105f, 0.125f, 0.145f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        val vertexShader = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            void main() {
                vec4 world = uModel * vec4(aPosition, 1.0);
                vWorldPosition = world.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """.trimIndent()
        val fragmentShader = """
            precision mediump float;
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 lightDir = normalize(vec3(-0.38, 0.72, 0.58));
                float diffuse = max(dot(n, lightDir), 0.0);
                vec3 viewDir = normalize(vec3(0.0, 0.0, 3.0) - vWorldPosition);
                vec3 halfDir = normalize(lightDir + viewDir);
                float specular = pow(max(dot(n, halfDir), 0.0), 28.0) * 0.10;
                vec3 base = vec3(0.66, 0.68, 0.70);
                vec3 color = base * (0.34 + diffuse * 0.68) + vec3(specular);
                gl_FragColor = vec4(color, 1.0);
            }
        """.trimIndent()
        program = createProgram(vertexShader, fragmentShader)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        Matrix.setLookAtM(view, 0, 0f, 0f, 2.8f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = max(1, width)
        viewportHeight = max(1, height)
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        Matrix.perspectiveM(projection, 0, 34f, aspect, 0.1f, 20f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (loadedPath != assetPath || mesh == null) {
            try {
                mesh = loadObj(assetPath)
                loadedPath = assetPath
            } catch (_: Exception) {
                mesh = null
                loadedPath = assetPath
            }
        }
        val current = mesh ?: return
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, 0f, -current.height * 0.5f, 0f)
        Matrix.rotateM(model, 0, rotationX, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, rotationY, 0f, 1f, 0f)
        val modelScale = 1.48f / current.height * zoom
        Matrix.scaleM(model, 0, modelScale, modelScale, modelScale)
        Matrix.multiplyMM(viewModel, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, viewModel, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        val positionBuffer = current.vertices.duplicate()
        positionBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 6 * 4, positionBuffer)
        val normalBuffer = current.vertices.duplicate()
        normalBuffer.position(3)
        GLES20.glEnableVertexAttribArray(normalHandle)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 6 * 4, normalBuffer)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, current.indexCount, GLES20.GL_UNSIGNED_SHORT, current.indices)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(normalHandle)
    }

    private fun loadObj(path: String): ObjMesh {
        val positions = ArrayList<FloatArray>()
        val normals = ArrayList<FloatArray>()
        val faces = ArrayList<Short>()
        var height = 0f
        context.assets.open(path).use { stream ->
            BufferedReader(InputStreamReader(stream)).useLines { lines ->
                lines.forEach { line ->
                    when {
                        line.startsWith("v ") -> {
                            val p = line.trim().split(Regex("\\s+")).drop(1).take(3).map { it.toFloat() }.toFloatArray()
                            positions.add(p)
                            height = max(height, p[1])
                        }
                        line.startsWith("vn ") -> normals.add(
                            line.trim().split(Regex("\\s+")).drop(1).take(3).map { it.toFloat() }.toFloatArray()
                        )
                        line.startsWith("f ") -> {
                            val face = line.trim().split(Regex("\\s+")).drop(1).map { token ->
                                val parts = token.split("/")
                                val vi = parts[0].toInt() - 1
                                val ni = if (parts.size >= 3 && parts[2].isNotEmpty()) parts[2].toInt() - 1 else vi
                                Pair(vi, ni)
                            }
                            for (i in 1 until face.size - 1) {
                                for ((vi, ni) in listOf(face[0], face[i], face[i + 1])) {
                                    // The bundled generator exports one normal per vertex.
                                    faces.add(vi.toShort())
                                }
                            }
                        }
                    }
                }
            }
        }
        val packed = FloatArray(positions.size * 6)
        for (i in positions.indices) {
            val p = positions[i]
            val n = normals.getOrNull(i) ?: floatArrayOf(0f, 1f, 0f)
            val offset = i * 6
            packed[offset] = p[0]; packed[offset + 1] = p[1]; packed[offset + 2] = p[2]
            packed[offset + 3] = n[0]; packed[offset + 4] = n[1]; packed[offset + 5] = n[2]
        }
        val vertexBuffer = ByteBuffer.allocateDirect(packed.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vertexBuffer.put(packed)
        vertexBuffer.position(0)
        val indexBuffer = ByteBuffer.allocateDirect(faces.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        for (index in faces) indexBuffer.put(index)
        indexBuffer.position(0)
        return ObjMesh(vertexBuffer, indexBuffer, faces.size, height)
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        return GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vertex)
            GLES20.glAttachShader(p, fragment)
            GLES20.glLinkProgram(p)
            val status = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(p)
                GLES20.glDeleteProgram(p)
                throw IllegalStateException("No se pudo crear el visor 3D: $log")
            }
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                throw IllegalStateException("Error de shader 3D: $log")
            }
        }
    }
}

@Composable
fun Mannequin3DPanel(store: AppStore) {
    val childTable = store.tables.firstOrNull { it.sizes.contains("2") && it.sizes.contains("16") }
        ?: Defaults.kidsTable()
    var gender by remember { mutableStateOf("nino") }
    var selectedSize by remember { mutableStateOf(if (childTable.sizes.contains(store.size)) store.size else "8") }
    val safeSize = if (childTable.sizes.contains(selectedSize)) selectedSize else "8"
    val asset = "mannequin3d/${gender}_talla_${safeSize}.obj"
    var viewer by remember { mutableStateOf<Mannequin3DView?>(null) }
    DisposableEffect(viewer) {
        val activeViewer = viewer
        onDispose { activeViewer?.onPause() }
    }

    SectionCard("Maniquí infantil 3D · niño y niña") {
        Text(
            "Modelo tridimensional real · arrastra para girar · pellizca para acercar o alejar",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Chip("Niño", gender == "nino") { gender = "nino" }
            Chip("Niña", gender == "nina") { gender = "nina" }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = { viewer?.resetCamera() }) { Text("Centrar") }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            childTable.sizes.filter { it.toIntOrNull()?.let { n -> n in 2..16 } == true }.forEach { size ->
                Chip("T$size", selectedSize == size) { selectedSize = size }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(420.dp),
                factory = { context ->
                    Mannequin3DView(context).also {
                        viewer = it
                        it.setModel(asset)
                    }
                },
                update = { view ->
                    viewer = view
                    view.setModel(asset)
                }
            )
        }
        Text(
            "Maniquí ${if (gender == "nino") "niño" else "niña"} · talla $safeSize · malla 3D independiente por talla",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Base anatómica neutra para visualizar prendas. Las medidas personalizadas de la tabla todavía no regeneran la malla 3D automáticamente.",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
