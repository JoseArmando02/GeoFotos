package com.example.geofotos;

import android.Manifest;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View; // Importar View
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


public class MainActivity extends AppCompatActivity {

    // --- Variables para la UI y la lógica ---
    private static final String TAG = "MainActivity";
    private RecyclerView recyclerViewFotos;
    private FotoAdapter fotoAdapter;
    private FloatingActionButton fabTomarFoto;
    private List<Uri> listaFotos = new ArrayList<>();

    // Lanzador para el permiso de lectura de galería
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    cargarFotosDelMediaStore();
                } else {
                    Toast.makeText(this, "Permiso de galería denegado", Toast.LENGTH_SHORT).show();
                }
            });



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Aquí se le pasa el ID "main" de tu ConstraintLayout
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 1. Conectar las Vistas del layout (RecyclerView y FAB)
        recyclerViewFotos = findViewById(R.id.recyclerViewFotos);
        fabTomarFoto = findViewById(R.id.fabTomarFoto);

        // 2. Configurar el RecyclerView
        fotoAdapter = new FotoAdapter(this);
        recyclerViewFotos.setAdapter(fotoAdapter);
        // Usar una cuadrícula de 3 columnas
        recyclerViewFotos.setLayoutManager(new GridLayoutManager(this, 3));

        // 3. Configurar el botón flotante
        fabTomarFoto.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, TakeFotoActivity.class);
            startActivity(intent);
        });

    }


    @Override
    protected void onResume() {
        super.onResume();
        // Cada vez que volvemos a esta pantalla (ej. después de tomar una foto),
        // recargamos la galería.
        pedirPermisoYLeerFotos();
    }

    private void pedirPermisoYLeerFotos() {
        // Determinar qué permiso pedir según la versión de Android
        String permisoRequerido;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
            permisoRequerido = Manifest.permission.READ_MEDIA_IMAGES;
        } else { // Android 12 y anteriores
            permisoRequerido = Manifest.permission.READ_EXTERNAL_STORAGE;
        }

        if (ContextCompat.checkSelfPermission(this, permisoRequerido) == PackageManager.PERMISSION_GRANTED) {
            // Permiso ya concedido
            cargarFotosDelMediaStore();
        } else {
            // Pedir el permiso
            requestPermissionLauncher.launch(permisoRequerido);
        }
    }

    /**
     * TIP 1: Realiza el query al MediaStore para obtener las imágenes.
     */
    private void cargarFotosDelMediaStore() {
        // Es una buena práctica hacer queries en un hilo secundario
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            List<Uri> fotosTemp = new ArrayList<>();

            // Columnas que queremos recuperar
            String[] projection = new String[]{
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.DATE_TAKEN
            };

            // Uri de la colección de imágenes externas
            Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;

            // Ordenar por fecha (las más nuevas primero)
            String sortOrder = MediaStore.Images.Media.DATE_TAKEN + " DESC";

            try (Cursor cursor = getContentResolver().query(
                    collection,
                    projection,
                    null, // selection (null trae todas)
                    null, // selectionArgs
                    sortOrder
            )) {
                if (cursor != null) {
                    int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);

                    while (cursor.moveToNext()) {
                        long id = cursor.getLong(idColumn);
                        // Construir la Uri específica para esta imagen
                        Uri contentUri = ContentUris.withAppendedId(collection, id);
                        fotosTemp.add(contentUri);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error al cargar fotos del MediaStore", e);
            }

            // Una vez cargadas las fotos, actualizamos el UI en el hilo principal
            runOnUiThread(() -> {
                listaFotos = fotosTemp;
                fotoAdapter.setFotos(listaFotos);
            });
        });
    }
}