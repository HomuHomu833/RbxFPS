package com.homuhomu833.rbxfps

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private companion object {
        const val ROBLOX = "com.roblox.client"
        const val TMP_DIR = "/data/local/tmp"
        const val ROBLOX_FILES = "/data/data/$ROBLOX/files"
        const val ROBLOX_DIR = "$ROBLOX_FILES/exe/ClientSettings"
        const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
        const val SHIZUKU_URL = "https://github.com/RikkaApps/Shizuku/releases"
        val FPS_VALUES = listOf(60, 90, 120, 144, 165, 200, 240)
        const val DEFAULT_FPS = 60
    }

    private lateinit var modeToggle: MaterialButtonToggleGroup
    private lateinit var fpsDropdown: MaterialAutoCompleteTextView
    private lateinit var logView: TextView

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        log(
            if (result == PackageManager.PERMISSION_GRANTED) "Shizuku permission granted. Tap the button again."
            else "Shizuku permission denied."
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Keep content clear of the status/navigation bars.
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        modeToggle = findViewById(R.id.modeToggle)
        fpsDropdown = findViewById(R.id.fpsDropdown)
        logView = findViewById(R.id.logView)

        fpsDropdown.setAdapter(
            ArrayAdapter(
                this,
                android.R.layout.simple_dropdown_item_1line,
                FPS_VALUES.map { "$it FPS" }
            )
        )
        fpsDropdown.setText("$DEFAULT_FPS FPS", false)

        Shizuku.addRequestPermissionResultListener(permListener)

        findViewById<View>(R.id.btnApply).setOnClickListener {
            val fps = selectedFps()
            exec("Apply $fps FPS") { root -> dirs(root).map { applyCmd(it, fps, root) } }
        }
        findViewById<View>(R.id.btnRemove).setOnClickListener {
            exec("Remove override") { root -> dirs(root).map { removeCmd(it) } }
        }
        findViewById<View>(R.id.btnStatus).setOnClickListener {
            exec("File status") { root -> dirs(root).map { statusCmd(it) } }
        }
        findViewById<View>(R.id.btnGame).setOnClickListener {
            exec("Mark Roblox as game") { root -> listOf(gameCmd(root)) }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }

    private fun selectedFps(): Int =
        fpsDropdown.text.toString().filter { it.isDigit() }.toIntOrNull() ?: DEFAULT_FPS

    private fun currentMode(): Mode =
        if (modeToggle.checkedButtonId == R.id.btnModeRoot) Mode.ROOT else Mode.SHIZUKU

    /** Root can also reach Roblox's own data folder. */
    private fun dirs(root: Boolean) = if (root) listOf(TMP_DIR, ROBLOX_DIR) else listOf(TMP_DIR)

    /** Returns true if the chosen backend is usable; otherwise shows why. */
    private fun ready(mode: Mode): Boolean {
        if (mode == Mode.ROOT) return true // libsu reports root failure with a clear message
        if (!Shizuku.pingBinder()) {
            log("Shizuku is not running.")
            runOnUiThread { if (!isFinishing) askForShizuku() }
            return false
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1)
            log("Requesting Shizuku permission...")
            return false
        }
        return true
    }

    /** Shizuku and Shizuku-next share one package; opens its download page when neither is installed. */
    private fun openShizuku() {
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(SHIZUKU_PKG).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_URL)))
        }
    }

    private fun askForShizuku() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Shizuku required")
            .setMessage("Start Shizuku, or pick Root.")
            .setPositiveButton("Open Shizuku") { _, _ -> openShizuku() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // The first Apply saves the old file as *.rbxfps.bak, or marks that there was none, so Remove can restore it.
    private fun applyCmd(dir: String, fps: Int, root: Boolean): String {
        val f = "$dir/ClientAppSettings.json"
        val cmd = "am force-stop $ROBLOX; mkdir -p $dir && " +
            "{ [ -e $f.rbxfps.bak ] || [ -e $f.rbxfps.none ] || cp $f $f.rbxfps.bak 2>/dev/null || touch $f.rbxfps.none; } && " +
            "echo '{\"FFlagGameBasicSettingsFramerateCap\":\"True\",\"DFIntTaskSchedulerTargetFps\":\"$fps\"}' > $f && " +
            "chmod 644 $f"
        if (!root) return "$cmd && cat $f"
        // Files root creates must belong to the folder's owner (shell, or Roblox), or they cannot be used.
        val (ref, paths) = if (dir == TMP_DIR) TMP_DIR to "$f $f.rbxfps.*" else ROBLOX_FILES to "$ROBLOX_FILES/exe"
        return "$cmd && { o=\$(stat -c %u:%g $ref); c=\$(ls -Zd $ref | cut -d' ' -f1); " +
            "chown -R \$o $paths 2>/dev/null; chcon -R \$c $paths 2>/dev/null; cat $f; }"
    }

    private fun removeCmd(dir: String): String {
        val f = "$dir/ClientAppSettings.json"
        val rmdir = if (dir == TMP_DIR) "" else "; rmdir $dir 2>/dev/null"
        return "am force-stop $ROBLOX; " +
            "if [ -e $f.rbxfps.bak ]; then mv $f.rbxfps.bak $f; " +
            "elif [ -e $f.rbxfps.none ]; then rm -f $f $f.rbxfps.none$rmdir; fi; echo $f restored"
    }

    // Samsung Game Booster only trusts the category hint, which Android accepts from the installer, as the shell user.
    private fun gameCmd(root: Boolean): String {
        val cmd = "pm set-installer $ROBLOX com.android.shell && " +
            "CLASSPATH=${applicationInfo.sourceDir} app_process /system/bin ${CatHint::class.java.name} 0 $ROBLOX"
        return if (root) "su 2000 -c '$cmd'" else cmd
    }

    private fun statusCmd(dir: String) = "ls -l $dir/ClientAppSettings.json 2>&1; cat $dir/ClientAppSettings.json 2>/dev/null"

    private fun exec(label: String, cmds: (root: Boolean) -> List<String>) {
        val mode = currentMode()
        log("$label...")
        Thread {
            if (!ready(mode)) return@Thread
            val results = cmds(mode == Mode.ROOT).map { Sh.run(mode, it) }
            log("$label: ${if (results.all { it.ok }) "OK" else "FAILED"}\n${results.joinToString("\n") { it.out }}")
        }.start()
    }

    /** Output shows only the latest result; each new message replaces the previous one. */
    private fun log(msg: String) {
        runOnUiThread { logView.text = msg }
    }
}
