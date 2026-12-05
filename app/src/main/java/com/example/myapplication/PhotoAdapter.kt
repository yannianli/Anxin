package com.example.myapplication

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File

/**
 * 照片列表 Adapter
 */
class PhotoAdapter(
    private var photos: List<File>,
    private val onItemClick: (File) -> Unit
) : RecyclerView.Adapter<PhotoAdapter.PhotoViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_photo, parent, false)
        return PhotoViewHolder(view, onItemClick)
    }

    override fun onBindViewHolder(holder: PhotoViewHolder, position: Int) {
        holder.bind(photos[position])
    }

    override fun getItemCount(): Int = photos.size

    fun updatePhotos(newPhotos: List<File>) {
        photos = newPhotos
        notifyDataSetChanged()
    }

    class PhotoViewHolder(
        itemView: View,
        private val onItemClick: (File) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val ivPhoto: ImageView = itemView.findViewById(R.id.iv_photo)
        private val tvFilename: TextView = itemView.findViewById(R.id.tv_filename)
        private val tvFilesize: TextView = itemView.findViewById(R.id.tv_filesize)

        fun bind(photo: File) {
            // 使用 Coil 加载图片
            try {
                val context = itemView.context
                val inputStream = photo.inputStream()
                val drawable = android.graphics.drawable.Drawable.createFromStream(inputStream, photo.absolutePath)
                inputStream.close()
                ivPhoto.setImageDrawable(drawable)
            } catch (e: Exception) {
                ivPhoto.setImageResource(android.R.drawable.ic_menu_gallery)
            }

            tvFilename.text = photo.name
            tvFilesize.text = formatFileSize(photo.length())

            itemView.setOnClickListener {
                onItemClick(photo)
            }
        }

        private fun formatFileSize(bytes: Long): String {
            return when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
                else -> "${bytes / (1024 * 1024 * 1024)} GB"
            }
        }
    }
}
