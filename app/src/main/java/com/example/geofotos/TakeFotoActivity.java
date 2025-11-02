package com.example.geofotos;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.exifinterface.media.ExifInterface; // Importante para los metadatos

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TakeFotoActivity extends AppCompatActivity {

    private static final String TAG = "TakeFotoActivity";

    // --- Variables ---
    private FusedLocationProviderClient fusedLocationClient;
    private Location ultimaUbicacionConocida;
    private Uri fotoTemporalUri; // Uri de la foto temporal (content://)
    private String fotoTemporalPath; // Ruta absoluta del archivo temporal (para EXIF)

    // Vistas de UI
    private ProgressBar progressBar;
    private TextView textViewInfo;

    // --- Lanzadores de Permisos y Actividades ---
    // Deben ser declarados como variables de la clase

    // 1. Lanzador para el permiso de GPS
    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    obtenerUbicacionActual();
                } else {
                    Toast.makeText(this, "Permiso de GPS denegado. No se añadirá geopunto.", Toast.LENGTH_SHORT).show();
                    // Si deniega GPS, continuamos para pedir permiso de cámara
                    pedirPermisoCamara();
                }
            });

    // 2. Lanzador para el permiso de Cámara
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    lanzarIntentDeCamara();
                } else {
                    Toast.makeText(this, "Permiso de cámara denegado.", Toast.LENGTH_SHORT).show();
                    finish(); // Salir si no da permiso de cámara
                }
            });

    // 3. Lanzador para la app de Cámara
    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success) {
                    // Foto tomada exitosamente, ahora procesamos
                    Log.d(TAG, "Foto tomada, URI temporal: " + fotoTemporalUri);
                    textViewInfo.setText("Procesando foto...");
                    progressBar.setVisibility(View.VISIBLE);
                    procesarYGuardarImagen();
                } else {
                    // El usuario canceló la cámara
                    Log.d(TAG, "El usuario canceló la captura");
                    finish();
                }
            });


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_take_foto);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // --- LÓGICA DE LA APLICACIÓN ---

        // 1. Conectar Vistas
        progressBar = findViewById(R.id.progressBar);
        textViewInfo = findViewById(R.id.textViewInfo);

        // 2. Inicializar el cliente de ubicación
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // 3. Inicia la cadena de permisos: GPS -> Cámara -> Lanzar
        pedirPermisoGps();
    }

    // --- CADENA DE EJECUCIÓN (PASO A PASO) ---

    /**
     * PASO 1: Pide permiso de GPS.
     */
    private void pedirPermisoGps() {
        textViewInfo.setText("Solicitando permiso de GPS...");
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            // Permiso ya concedido, obtener ubicación
            obtenerUbicacionActual();
        } else {
            // Pedir permiso
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    /**
     * PASO 2: Obtiene la última ubicación (si el permiso se concedió).
     * TIP 2: Leer del GPS inmediatamente.
     */
    private void obtenerUbicacionActual() {
        textViewInfo.setText("Obteniendo ubicación GPS...");

        // Esta comprobación es requerida por el linter, aunque ya la hicimos
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            pedirPermisoCamara(); // Saltar a cámara si algo falla
            return;
        }

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        ultimaUbicacionConocida = location;
                        Log.d(TAG, "Ubicación obtenida: " + location.getLatitude() + ", " + location.getLongitude());
                    } else {
                        Log.w(TAG, "No se pudo obtener la última ubicación (puede estar desactivado).");
                        Toast.makeText(this, "No se pudo obtener ubicación. ¿GPS activado?", Toast.LENGTH_SHORT).show();
                    }
                    // Con o sin ubicación, pasamos al siguiente paso
                    pedirPermisoCamara();
                })
                .addOnFailureListener(this, e -> {
                    Log.e(TAG, "Error al obtener ubicación", e);
                    pedirPermisoCamara(); // Continuar incluso si falla el GPS
                });
    }

    /**
     * PASO 3: Pide permiso de Cámara.
     */
    private void pedirPermisoCamara() {
        textViewInfo.setText("Solicitando permiso de cámara...");
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            // Permiso ya concedido, lanzar cámara
            lanzarIntentDeCamara();
        } else {
            // Pedir permiso
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    /**
     * PASO 4: Lanza la app de cámara.
     */
    private void lanzarIntentDeCamara() {
        textViewInfo.setText("Iniciando cámara...");
        File archivoFotoTemporal;
        try {
            // 1. Crear un archivo temporal en el caché de la app
            archivoFotoTemporal = crearArchivoImagenTemporal();
            fotoTemporalPath = archivoFotoTemporal.getAbsolutePath();

            // 2. Obtener una Uri para ese archivo usando el FileProvider
            // La autoridad "com.example.geofotos.fileprovider" debe coincidir con el AndroidManifest.xml
            fotoTemporalUri = FileProvider.getUriForFile(
                    this,
                    "com.example.geofotos.fileprovider",
                    archivoFotoTemporal
            );

            // 3. Lanzar la cámara, pasándole la Uri donde debe guardar la foto
            takePictureLauncher.launch(fotoTemporalUri);

        } catch (IOException ex) {
            Log.e(TAG, "Error al crear archivo temporal", ex);
            Toast.makeText(this, "Error al iniciar cámara", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    /**
     * PASO 5: Procesa la imagen (EXIF) y la guarda en la galería.
     * Se ejecuta después de que el 'takePictureLauncher' tiene éxito.
     */
    private void procesarYGuardarImagen() {
        // El procesamiento de archivos debe ir en un hilo secundario
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try {
                // --- TIP 3: Usar ExifInterface para escribir metadatos ---
                // ¡IMPORTANTE! ExifInterface necesita la RUTA absoluta del archivo (Path),
                // no la Uri (content://)
                ExifInterface exifInterface = new ExifInterface(fotoTemporalPath);

                // Añadir Fecha y Hora (La cámara suele hacerlo, pero lo aseguramos)
                String timestamp = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.getDefault()).format(new Date());
                exifInterface.setAttribute(ExifInterface.TAG_DATETIME, timestamp);
                exifInterface.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, timestamp);
                exifInterface.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, timestamp);

                // Añadir GPS (si lo obtuvimos)
                if (ultimaUbicacionConocida != null) {
                    exifInterface.setGpsInfo(ultimaUbicacionConocida); // Método fácil para guardar GPS
                    Log.d(TAG, "Datos GPS escritos en EXIF.");
                } else {
                    Log.w(TAG, "No hay datos GPS para escribir en EXIF.");
                }

                // ¡CRUCIAL! Guardar los atributos modificados en el archivo
                exifInterface.saveAttributes();
                Log.d(TAG, "Metadatos EXIF guardados en el archivo temporal.");

                // --- Guardar la imagen en la Galería (MediaStore) ---
                guardarFotoEnMediaStore(fotoTemporalPath);

                // --- Limpieza y finalización ---
                new File(fotoTemporalPath).delete(); // Borrar el archivo temporal del caché
                Log.d(TAG, "Archivo temporal borrado.");

                // Volver a MainActivity (en el hilo principal)
                runOnUiThread(this::finish);

            } catch (IOException e) {
                Log.e(TAG, "Error al procesar EXIF o guardar en MediaStore", e);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Error al guardar la foto", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        });
    }

    // --- MÉTODOS DE AYUDA (Helpers) ---

    /**
     * Crea un archivo .jpg temporal en el directorio de caché externo de la app.
     */
    private File crearArchivoImagenTemporal() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String imageFileName = "JPEG_" + timeStamp + "_";
        File storageDir = getExternalCacheDir(); // Directorio de caché
        return File.createTempFile(
                imageFileName,  /* prefijo */
                ".jpg",         /* sufijo */
                storageDir      /* directorio */
        );
    }

    /**
     * Copia el archivo (con sus metadatos EXIF) desde el caché a la galería
     * pública (MediaStore), ubicándola en la carpeta "Pictures/GeoFotos".
     */
    private void guardarFotoEnMediaStore(String pathDelArchivo) throws IOException {
        String nombreArchivo = new File(pathDelArchivo).getName();

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, nombreArchivo);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");

        // Indicar la carpeta donde se guardará (dentro de "Pictures")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ usa esta ruta relativa
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + File.separator + "GeoFotos");
        }
        // Nota: Para Android < 10, se usaría MediaStore.Images.Media.DATA,
        // pero el método insert() lo maneja si RELATIVE_PATH no está.

        // 1. Obtener la Uri final en la galería (crea la entrada en MediaStore)
        Uri uriFinal = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uriFinal == null) {
            throw new IOException("No se pudo crear la entrada en MediaStore");
        }

        // 2. Copiar los bytes del archivo temporal (con EXIF) a la Uri final
        try (InputStream in = new FileInputStream(pathDelArchivo);
             OutputStream out = getContentResolver().openOutputStream(uriFinal)) {

            if (out == null) {
                throw new IOException("No se pudo abrir OutputStream para la Uri final");
            }

            byte[] buf = new byte[1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
        Log.d(TAG, "Foto copiada a la galería pública: " + uriFinal);
    }
}