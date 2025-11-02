package com.example.geofotos;
import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import java.util.ArrayList;
import java.util.List;
public class FotoAdapter extends RecyclerView.Adapter<FotoAdapter.FotoViewHolder> {
    private Context context;
    private List<Uri> fotos = new ArrayList<>();

    public FotoAdapter(Context context) {
        this.context = context;
    }

    public void setFotos(List<Uri> fotos) {
        this.fotos = fotos;
        notifyDataSetChanged(); // Recarga la lista
    }

    @NonNull
    @Override
    public FotoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // "Infla" (crea) el layout item_foto.xml para cada celda
        View view = LayoutInflater.from(context).inflate(R.layout.item_foto, parent, false);
        return new FotoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FotoViewHolder holder, int position) {
        // Obtiene la Uri de la foto para esta posición
        Uri fotoUri = fotos.get(position);

        // Usa Glide para cargar la imagen eficientemente
        Glide.with(context)
                .load(fotoUri)
                .centerCrop()
                .into(holder.imageViewFoto);
    }

    @Override
    public int getItemCount() {
        return fotos.size();
    }

    // El ViewHolder "sostiene" la vista de cada ítem
    static class FotoViewHolder extends RecyclerView.ViewHolder {
        ImageView imageViewFoto;

        public FotoViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewFoto = itemView.findViewById(R.id.imageViewFoto);
        }
    }
}
