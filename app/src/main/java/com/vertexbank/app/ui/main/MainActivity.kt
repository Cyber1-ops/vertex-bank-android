package com.vertexbank.app.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.widget.Toast
import com.vertexbank.app.data.remote.SessionEvents
import com.vertexbank.app.notifications.TransferNotifier
import com.vertexbank.app.notifications.TransferWatchService
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import com.vertexbank.app.ui.common.enableVertexEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.snackbar.Snackbar
import com.vertexbank.app.R
import com.vertexbank.app.databinding.ActivityMainBinding
import com.vertexbank.app.ui.auth.AuthActivity
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.SnackbarAnchorProvider
import com.vertexbank.app.ui.common.applySystemBarInsets

/**
 * Activity 3 – the banking area. Single toolbar + bottom navigation, every screen is a
 * Fragment inside main_nav_graph (Navigation Component).
 */
class MainActivity : AppCompatActivity(), SnackbarAnchorProvider {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private val viewModel: MainViewModel by viewModels { AppViewModelFactory }

    private val topLevelDestinations = setOf(
        R.id.dashboardFragment, R.id.accountsFragment, R.id.transferFragment,
        R.id.cardsFragment, R.id.moreFragment
    )
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        enableVertexEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (!viewModel.isLoggedIn) { // e.g. session cleared while the app was in background
            goToLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.applySystemBarInsets(top = true, bottom = false)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        navController = navHost.navController
        appBarConfiguration = AppBarConfiguration(topLevelDestinations)
        setupActionBarWithNavController(navController, appBarConfiguration)
        binding.bottomNav.setupWithNavController(navController)

        // Bottom navigation is only shown on the 5 main tabs.
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNav.isVisible = destination.id in topLevelDestinations
            ViewCompat.requestApplyInsets(binding.navHost)
        }
        setupContentInsets()

        viewModel.loggedOut.observe(this) { event -> event.getIfNotHandled()?.let { goToLogin() } }

        // "You received AED 100.00 from Sara Ali" – also shown in the app while it is open.
        TransferNotifier.latest.observe(this) { event ->
            event.getIfNotHandled()?.let { msg ->
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).setAnchorView(snackbarAnchor()).show()
            }
        }
        askNotificationPermission()
        // Server mode: keep syncing (and notifying) even when the app is in the background.
        TransferWatchService.start(this)

        // Server restarted / session timed out: log in again instead of failing silently.
        SessionEvents.expired.observe(this) { event ->
            event.getIfNotHandled()?.let {
                Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show()
                viewModel.logout()
            }
        }
        viewModel.syncMessage.observe(this) { event ->
            event.getIfNotHandled()?.let { msg ->
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_SHORT).setAnchorView(snackbarAnchor()).show()
            }
        }
    }

    /** Android 13+ asks the user before an app may post notifications. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* result not needed */ }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Keeps fragment content above the keyboard / navigation bar (edge-to-edge). */
    private fun setupContentInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.navHost) { v, insets ->
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            val bottom = if (binding.bottomNav.isVisible) {
                (ime - binding.bottomNav.height).coerceAtLeast(0)
            } else {
                maxOf(ime, bars)
            }
            v.updatePadding(bottom = bottom)
            insets
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        menu.findItem(R.id.action_sync)?.isVisible = viewModel.isServerMode
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_logout -> { viewModel.logout(); true }
        R.id.action_sync -> { viewModel.sync(); true }
        // "About" has the same id as the activity destination, so NavigationUI opens it.
        else -> NavigationUI.onNavDestinationSelected(item, navController) || super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()

    override fun snackbarAnchor(): View? =
        if (::binding.isInitialized && binding.bottomNav.isVisible) binding.bottomNav else null

    private fun goToLogin() {
        TransferWatchService.stop(this)
        startActivity(
            Intent(this, AuthActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}
