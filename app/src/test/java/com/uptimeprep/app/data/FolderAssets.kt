package com.uptimeprep.app.data

import java.io.File

/** The app's assets read straight from the source folder, for JVM tests. */
class FolderAssets(private val root: File) : AssetSource {
    override fun list(dir: String): List<String> = File(root, dir).list()?.toList().orEmpty()
    override fun read(path: String): String? = File(root, path).takeIf { it.isFile }?.readText()
}
