package com.magi.testapp.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.magi.testapp.ui.home.HomeScreen
import com.magi.testapp.ui.t1.T1Screen
import com.magi.testapp.ui.t2.T2Screen
import com.magi.testapp.ui.t3.T3Screen
import com.magi.testapp.ui.t4.T4Screen
import com.magi.testapp.ui.t5.T5Screen
import com.magi.testapp.ui.t6.T6Screen

@Composable
fun NavGraph(navController: NavHostController, env: String) {
    NavHost(navController = navController, startDestination = Screen.Home.route) {
        composable(Screen.Home.route) {
            HomeScreen(
                onTestSelected = { screen -> navController.navigate(screen.route) }
            )
        }
        composable(Screen.T1.route) { T1Screen(env = env) }
        composable(Screen.T2.route) { T2Screen(env = env) }
        composable(Screen.T3.route) { T3Screen(env = env) }
        composable(Screen.T4.route) { T4Screen(env = env) }
        composable(Screen.T5.route) { T5Screen(env = env) }
        composable(Screen.T6.route) { T6Screen(env = env) }
    }
}
