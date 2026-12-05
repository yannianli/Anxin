package com.example.myapplication

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.example.myapplication.databinding.ActivityPhotoListBinding
import com.example.myapplication.databinding.DialogPhotoPreviewBinding
import java.io.File

/**
 * 拍摄的照片列表 - 使用 XML 布局和 ViewBinding
 */
class PhotoListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPhotoListBinding
    private lateinit var adapter: PhotoAdapter
    private var currentPhotos: List<File> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 初始化 ViewBinding
        binding = ActivityPhotoListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupClickListeners()
        loadPhotos()
    }

    private fun setupRecyclerView() {
        adapter = PhotoAdapter(emptyList()) { photo ->
            showPhotoPreview(photo)
        }

        binding.recyclerPhotos.apply {
            layoutManager = GridLayoutManager(this@PhotoListActivity, 2)
            adapter = this@PhotoListActivity.adapter
        }
    }

    private fun setupClickListeners() {
        binding.btnClearAll.setOnClickListener {
            if (currentPhotos.isNotEmpty()) {
                clearAllPhotos()
            }
        }
    }

    private fun loadPhotos() {
        Thread {
            val saveDir = File(filesDir, "face_auth_failures")
            val photoFiles = if (saveDir.exists()) {
                saveDir.listFiles()
                    ?.filter { it.extension == "jpg" }
                    ?.sortedByDescending { it.lastModified() }
                    ?: emptyList()
            } else {
                emptyList()
            }
            runOnUiThread {
                currentPhotos = photoFiles
                adapter.updatePhotos(photoFiles)
                updateUI(photoFiles)
            }
        }.start()
    }

    private fun updateUI(photos: List<File>) {
        // 更新标题
        binding.tvTitle.text = "拍摄的照片 (${photos.size})"

        // 更新统计信息
        if (photos.isNotEmpty()) {
            val totalSize = photos.sumOf { it.length() }
            binding.tvStats.text = "总大小: ${formatFileSize(totalSize)}"
            binding.cardStats.visibility = View.VISIBLE
            binding.btnClearAll.visibility = View.VISIBLE
        } else {
            binding.cardStats.visibility = View.GONE
            binding.btnClearAll.visibility = View.GONE
        }

        // 显示/隐藏空状态
        if (photos.isEmpty()) {
            binding.recyclerPhotos.visibility = View.GONE
            binding.layoutEmpty.visibility = View.VISIBLE
        } else {
            binding.recyclerPhotos.visibility = View.VISIBLE
            binding.layoutEmpty.visibility = View.GONE
        }
    }

    private fun showPhotoPreview(photo: File) {
        val dialogBinding = DialogPhotoPreviewBinding.inflate(layoutInflater)

        // 加载图片
        try {
            val inputStream = photo.inputStream()
            val drawable = android.graphics.drawable.Drawable.createFromStream(inputStream, photo.absolutePath)
            inputStream.close()
            dialogBinding.ivPreview.setImageDrawable(drawable)
        } catch (e: Exception) {
            dialogBinding.ivPreview.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        // 设置文件信息
        dialogBinding.tvPreviewFilename.text = photo.name
        dialogBinding.tvPreviewFilesize.text = "大小: ${formatFileSize(photo.length())}"

        // 创建对话框
        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        // 分享按钮
        dialogBinding.btnShare.setOnClickListener {
            sharePhoto(photo)
            dialog.dismiss()
        }

        // 删除按钮
        dialogBinding.btnDelete.setOnClickListener {
            deletePhoto(photo) {
                dialog.dismiss()
            }
        }

        // 关闭按钮
        dialogBinding.btnClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun deletePhoto(photo: File, onComplete: () -> Unit) {
        Thread {
            val deleted = photo.delete()
            runOnUiThread {
                if (deleted) {
                    Toast.makeText(this, "照片已删除", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "删除失败", Toast.LENGTH_SHORT).show()
                }
                onComplete()
                loadPhotos()
            }
        }.start()
    }

    private fun clearAllPhotos() {
        Thread {
            val saveDir = File(filesDir, "face_auth_failures")
            val deleted = if (saveDir.exists()) {
                saveDir.listFiles()?.all { it.delete() } ?: false
            } else {
                true
            }
            runOnUiThread {
                if (deleted) {
                    Toast.makeText(this, "所有照片已清空", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "清空失败", Toast.LENGTH_SHORT).show()
                }
                loadPhotos()
            }
        }.start()
    }

    private fun sharePhoto(photo: File) {
        try {
            // 使用 FileProvider 分享文件
            val uri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "com.example.myapplication.fileprovider",
                photo
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(intent, "分享照片"))
        } catch (e: Exception) {
            Toast.makeText(this, "分享失败: ${e.message}", Toast.LENGTH_SHORT).show()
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
