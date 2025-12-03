package com.example.aura

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.aura.analisis_colorimetria.AnalisisColorimetriaScreen
import com.example.aura.analisis_cuerpo.AnalisisCorporalViewModel
import com.example.aura.analisis_colorimetria.ResultadoColorScreen
import com.example.aura.analisis_cuerpo.screens.AnalisisCorporalScreen
import com.example.aura.crear_usuario.CrearUsuarioScreen
import com.example.aura.crear_usuario.EstadoLogin
import com.example.aura.crear_usuario.EstadoRegistro
import com.example.aura.crear_usuario.ForgotPasswordScreen
import com.example.aura.crear_usuario.LoginScreen
import com.example.aura.crear_usuario.LoginViewModel
import com.example.aura.home.AppDrawerContent
import com.example.aura.home.HomeScreen
import com.example.aura.home.HomeViewModel
import com.example.aura.crear_usuario.CrearUsuarioViewModel
import com.example.aura.home.MisDatosScreen
import com.example.aura.home.MisDatosViewModel
import com.example.aura.recomendaciones.RecomendacionesScreen
import com.example.aura.ui.theme.AURATheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.aura.favoritos.FavoritosScreen
import android.content.Context
import com.example.aura.analisis_colorimetria.AnalisisColorimetriaViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider


@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
class MainActivity : ComponentActivity() {

    private val TAG = "MainActivity_DEBUG"
    // ViewModels inyectados a nivel de actividad
    private val homeViewModel: HomeViewModel by viewModels()
    private val loginViewModel: LoginViewModel by viewModels()

    private val misDatosViewModel: MisDatosViewModel by viewModels()

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, " MainActivity onCreate() iniciado")
        enableEdgeToEdge()

        setContent {
            AURATheme {
                // 1. INICIALIZACIÓN DE VARIABLES GLOBALES DE UI
                val navController = rememberNavController()
                val windowSizeClass = calculateWindowSizeClass(this)
                val scope = rememberCoroutineScope()
                val context = LocalContext.current

                // 2. ESTADO PARA LAS NOTIFICACIONES PERSONALIZADAS (SNACKBAR)
                val snackbarHostState = remember { SnackbarHostState() }
                var tipoMensajeActual by remember { mutableStateOf(TipoMensaje.INFO) }

                // Función auxiliar para mostrar mensajes bonitos desde cualquier parte
                fun mostrarMensaje(texto: String, tipo: TipoMensaje) {
                    tipoMensajeActual = tipo
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            message = texto,
                            duration = SnackbarDuration.Short
                        )
                    }
                }

                // 3. ESTADOS DE CONTROL DE SESIÓN
                var isCerrandoSesion by remember { mutableStateOf(false) }
                var debeBloquearHome by remember { mutableStateOf(false) }

                // 4. FUNCIÓN DE LOGOUT CORREGIDA
                fun cerrarSesionCompleta() {
                    Log.d(TAG, "cerrarSesionCompleta() llamado")
                    isCerrandoSesion = true
                    debeBloquearHome = true
                    mostrarMensaje("Cerrando sesión...", TipoMensaje.INFO)

                    homeViewModel.limpiarDatos()
                    loginViewModel.resetearEstado()

                    lifecycleScope.launch {
                        delay(1500) // Pequeña espera visual
                        auth.signOut()

                        // Navegación segura
                        navController.navigate(Rutas.Login.ruta) {
                            popUpTo(0) { inclusive = true } // Borra todo el historial
                            launchSingleTop = true
                        }

                        // Reseteo de banderas
                        isCerrandoSesion = false
                        debeBloquearHome = false
                        mostrarMensaje("Sesión cerrada correctamente", TipoMensaje.EXITO)
                    }
                }

                // 5. SCAFFOLD GLOBAL (Contiene el sistema de notificaciones)
                Scaffold(
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            // Aquí usamos tu componente visual personalizado
                            AuraSnackbar(snackbarData = data, tipo = tipoMensajeActual)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background
                ) { paddingValues ->

                    // 6. NAVHOST PRINCIPAL (Dentro del Scaffold)
                    // NOTA: Ya NO creamos otro 'navController' aquí adentro. Usamos el de arriba.
                    NavHost(
                        navController = navController,
                        startDestination = "splash_screen", // Siempre iniciamos en Splash
                        modifier = Modifier.padding(paddingValues),
                        enterTransition = { fadeIn(animationSpec = tween(700)) },
                        exitTransition = { fadeOut(animationSpec = tween(700)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(700)) },
                        popExitTransition = { fadeOut(animationSpec = tween(700)) }
                    ) {

                        // --- SPLASH SCREEN (Carga inicial inteligente) ---
                        composable("splash_screen") {
                            LoadingScreen(mensaje = "Conectando con tu esencia...")

                            LaunchedEffect(Unit) {
                                delay(2000)
                                val usuarioActual = auth.currentUser
                                if (usuarioActual != null) {
                                    Log.d("Navegacion", "Usuario detectado, yendo a Home")
                                    homeViewModel.cargarDatos()
                                    navController.navigate(Rutas.Home.ruta) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                } else {
                                    Log.d("Navegacion", "Sin usuario, yendo a Login")
                                    navController.navigate(Rutas.Login.ruta) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                        }

                        // --- LOGIN ---
                        composable(Rutas.Login.ruta) {
                            val estadoLogin by loginViewModel.estadoLogin.collectAsState()

                            // Mostrar errores del ViewModel en el Snackbar bonito
                            LaunchedEffect(estadoLogin) {
                                if (estadoLogin is EstadoLogin.Error) {
                                    mostrarMensaje(
                                        (estadoLogin as EstadoLogin.Error).mensaje,
                                        TipoMensaje.ERROR
                                    )
                                }
                            }

                            Crossfade(targetState = estadoLogin, label = "LoginAnim") { estado ->
                                if (estado is EstadoLogin.Cargando) {
                                    LoadingScreen(mensaje = "Verificando credenciales...")
                                } else {
                                    LoginScreen(
                                        viewModel = loginViewModel,
                                        onLoginExitoso = {
                                            mostrarMensaje("¡Bienvenido de nuevo!", TipoMensaje.EXITO)
                                            isCerrandoSesion = false
                                            debeBloquearHome = false
                                            homeViewModel.cargarDatos()
                                            navController.navigate(Rutas.Home.ruta) {
                                                popUpTo(Rutas.Login.ruta) { inclusive = true }
                                            }
                                        },
                                        onNavigateToRegister = { navController.navigate(Rutas.Registro.ruta) },
                                        onNavigateToForgotPassword = { navController.navigate(Rutas.Contran.ruta) }
                                    )
                                }
                            }
                        }

                        // --- REGISTRO ---
                        composable(Rutas.Registro.ruta) {
                            val registroViewModel: CrearUsuarioViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
                            val estadoRegistro by registroViewModel.estadoRegistro.collectAsState()
                            LaunchedEffect(estadoRegistro) {
                                if (estadoRegistro is EstadoRegistro.Error) {
                                    mostrarMensaje(
                                        (estadoRegistro as EstadoRegistro.Error).mensaje,
                                        TipoMensaje.ERROR
                                    )
                                }
                            }
                            CrearUsuarioScreen(
                                viewModel = registroViewModel,
                                onRegistroExitoso = {
                                    mostrarMensaje("Cuenta creada con éxito", TipoMensaje.EXITO)
                                    navController.navigate(Rutas.Home.ruta) {
                                        popUpTo(Rutas.Login.ruta) { inclusive = true }
                                    }
                                },
                                onNavigateToLogin = { navController.popBackStack() }
                            )
                        }

                        // --- HOME ---
                        composable(Rutas.Home.ruta) {
                            // Bloqueo visual si estamos saliendo
                            if (debeBloquearHome || isCerrandoSesion) {
                                LoadingScreen(mensaje = "Cerrando sesión...")
                                return@composable
                            }

                            // Verificación extra de seguridad
                            val currentUser = auth.currentUser
                            if (currentUser == null) {
                                LaunchedEffect(Unit) {
                                    if (!isCerrandoSesion) {
                                        navController.navigate(Rutas.Login.ruta) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                }
                                LoadingScreen(mensaje = "Redirigiendo...")
                                return@composable
                            }

                            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                            val userData by homeViewModel.userData.collectAsState()

                            // Aseguramos que el drawer empiece cerrado
                            LaunchedEffect(Unit) { drawerState.close() }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                ModalNavigationDrawer(
                                    drawerState = drawerState,
                                    drawerContent = {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {

                                            AppDrawerContent(
                                                nombreUsuario = userData.nombre,
                                                onNavigateToHome = { scope.launch { drawerState.close() } },
                                                onNavigateToProfile = {
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate(Rutas.MisDatos.ruta)
                                                },
                                                onNavigateToFavorites = {
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate(Rutas.Favorites.ruta)
                                                },
                                                onNavigateToColorimetria = {
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate(Rutas.AnalisisC.ruta)
                                                },
                                                onNavigateToCorporal = {
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate(Rutas.AnalisisB.ruta)
                                                },
                                                onNavigateToRecomendaciones = {
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate(Rutas.Recomendaciones.ruta)
                                                },
                                                onNavigateToMisDatos = {
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate(Rutas.MisDatos.ruta)
                                                },
                                                onLogout = { cerrarSesionCompleta() } // Usamos la nueva función
                                            )
                                        }
                                    }
                                ) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {

                                        HomeScreen(
                                            windowWidthSizeClass = windowSizeClass.widthSizeClass,
                                            viewModel = homeViewModel,
                                            onMenuClick = { scope.launch { drawerState.open() } },
                                            onNavigateToFavorites = {
                                                navController.navigate(Rutas.Favorites.ruta) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onNavigateToAnalisisColor = {
                                                navController.navigate(Rutas.AnalisisC.ruta) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onNavigateToResultadoColor = { _ ->
                                                navController.navigate(Rutas.ResultadoColor.ruta) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onNavigateToCorporal = {
                                                navController.navigate(Rutas.AnalisisB.ruta) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onNavigateToHistorial = {
                                                navController.navigate(Rutas.Recomendaciones.ruta) {
                                                    launchSingleTop = true
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // --- ANÁLISIS COLORIMETRÍA ---
                        composable(Rutas.AnalisisC.ruta) {
                            var isLoading by remember { mutableStateOf(true) }
                            var canGoBack by remember { mutableStateOf(true) }

                            LaunchedEffect(Unit) {
                                delay(1500)
                                isLoading = false
                            }

                            if (isLoading) {
                                LoadingScreen()
                            } else {
                                AnalisisColorimetriaScreen(
                                    onBackClick = {
                                        if (canGoBack && navController.currentDestination?.route == Rutas.AnalisisC.ruta) {
                                            canGoBack = false
                                            isLoading = true
                                            scope.launch {
                                                delay(800)
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        composable(Rutas.Favorites.ruta) {
                            var isLoading by remember { mutableStateOf(true) }
                            var canGoBack by remember { mutableStateOf(true) }

                            // Animación de Entrada
                            LaunchedEffect(Unit) {
                                delay(1000)
                                isLoading = false
                            }

                            if (isLoading) {
                                LoadingScreen(mensaje = "Cargando tus favoritos...")
                            } else {
                                FavoritosScreen(
                                    onBackClick = {
                                        // Animación de Salida
                                        if (canGoBack && navController.currentDestination?.route == Rutas.Favorites.ruta) {
                                            canGoBack = false
                                            isLoading = true
                                            scope.launch {
                                                delay(500)
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // --- RESULTADO COLOR ---
                        composable(Rutas.ResultadoColor.ruta) {
                            // Nota: Aquí quizás no quieras animación de ENTRADA si vienes directo del análisis,
                            // pero sí la de SALIDA. Si quieres ambas, descomenta el LaunchedEffect.

                            var isLoading by remember { mutableStateOf(false) } // Empieza en false si ya cargó antes
                            var canGoBack by remember { mutableStateOf(true) }

                            if (isLoading) {
                                LoadingScreen(mensaje = "Guardando resultados...")
                            } else {
                                ResultadoColorScreen(
                                    onBackClick = {
                                        if (canGoBack && navController.currentDestination?.route == Rutas.ResultadoColor.ruta) {
                                            canGoBack = false
                                            isLoading = true
                                            scope.launch {
                                                delay(800)
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // --- OLVIDÉ MI CONTRASEÑA ---
                        composable(Rutas.Contran.ruta) {
                            ForgotPasswordScreen(
                                viewModel = loginViewModel,
                                onBackToLogin = {
                                    if (navController.currentDestination?.route == Rutas.Contran.ruta) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }

                        // --- MIS DATOS ---
                        composable(Rutas.MisDatos.ruta) {
                            var isLoading by remember { mutableStateOf(true) }
                            var canGoBack by remember { mutableStateOf(true) }

                            LaunchedEffect(Unit) {
                                delay(1000) // Un poco más rápido para datos
                                isLoading = false
                            }

                            if (isLoading) {
                                LoadingScreen(mensaje = "Cargando perfil...")
                            } else {
                                MisDatosScreen(
                                    onBackClick = {
                                        if (canGoBack && navController.currentDestination?.route == Rutas.MisDatos.ruta) {
                                            canGoBack = false
                                            isLoading = true
                                            scope.launch {
                                                delay(500)
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // --- RECOMENDACIONES ---
                        composable(Rutas.Recomendaciones.ruta) {
                            var isLoading by remember { mutableStateOf(true) }
                            var canGoBack by remember { mutableStateOf(true) }
                            LaunchedEffect(Unit) {
                                delay(1500) // Tiempo de carga inicial (igual que en tus otras pantallas)
                                isLoading = false
                            }

                            if (isLoading) {
                                // Pantalla de carga mientras entra o sale
                                LoadingScreen(mensaje = "Preparando tus outfits...")
                            } else {
                                // Pantalla real
                                RecomendacionesScreen(
                                    onBackClick = {
                                        // 3. Lógica de salida con animación
                                        if (canGoBack && navController.currentDestination?.route == Rutas.Recomendaciones.ruta) {
                                            canGoBack = false // Bloqueamos para evitar doble clic
                                            isLoading = true  // Mostramos LoadingScreen de nuevo
                                            scope.launch {
                                                delay(800) // Esperamos un poco para que se vea la animación
                                                navController.popBackStack() // Regresamos
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // --- OTRAS RUTAS (Placeholders) ---
                        composable(Rutas.Profile.ruta) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Perfil") }
                        }
                        composable(Rutas.Historial.ruta) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Historial") }
                        }
                        // --- ANÁLISIS CORPORAL (Integrado) ---
                        composable(Rutas.AnalisisB.ruta) {
                            val viewModelCorporal: AnalisisCorporalViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

                            // 1. Estados para controlar la animación
                            var isLoading by remember { mutableStateOf(true) }
                            var canGoBack by remember { mutableStateOf(true) }

                            // 2. Animación de Entrada (Simula carga al abrir)
                            LaunchedEffect(Unit) {
                                delay(1500)
                                isLoading = false
                            }

                            if (isLoading) {
                                // Mensaje personalizado para corporal
                                LoadingScreen(mensaje = "Escaneando silueta...")
                            } else {
                                AnalisisCorporalScreen(
                                    viewModel = viewModelCorporal,
                                    onBackClick = {
                                        // 3. Lógica de Salida (Muestra loading antes de salir)
                                        if (canGoBack && navController.currentDestination?.route == Rutas.AnalisisB.ruta) {
                                            canGoBack = false
                                            isLoading = true
                                            scope.launch {
                                                delay(800) // Tiempo para ver la animación de salida
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}