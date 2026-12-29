package com.granulyx.fm.data

import java.io.File
import java.nio.file.Files

/** Private paths only. Never follow a symlink while inspecting or deleting a disposable tree. */
object SafeStorage {
    fun isReferenced(file: File, paths: Collection<String>): Boolean {
        val tree = file.canonicalFile.toPath()
        return paths.any { File(it).canonicalFile.toPath().startsWith(tree) }
    }
    fun child(root: File, relative: String): File {
        val base = root.canonicalFile
        val target = File(base,relative).absoluteFile.toPath().normalize().toFile()
        require(target.toPath().startsWith(base.toPath()) && target != base) { "Path outside disposable storage." }
        var part: File? = target
        while(part != null && part != base) { require(!Files.isSymbolicLink(part.toPath())) { "Symbolic links cannot be cleaned." }; part = part.parentFile }
        require(target.canonicalFile == target) { "Path resolves outside disposable storage." }
        return target
    }
    fun inspect(root: File, file: File): List<File> {
        val input = file.absoluteFile.toPath().normalize()
        val aliasRoot = root.absoluteFile.toPath().normalize()
        val canonicalRoot = root.canonicalFile.toPath()
        val relative = when {
            input.startsWith(aliasRoot) -> aliasRoot.relativize(input)
            input.startsWith(canonicalRoot) -> canonicalRoot.relativize(input)
            else -> error("Path outside disposable storage.")
        }
        val target = child(root,relative.toString())
        val result = mutableListOf<File>()
        fun visit(node: File) {
            child(root,node.relativeTo(root.canonicalFile).path)
            if(node.isDirectory) {
                val children = node.listFiles() ?: error("Cannot read temporary directory.")
                children.sortedBy { it.name }.forEach(::visit)
            } else require(node.isFile) { "Not a regular temporary file." }
            result += node
        }
        if(target.exists()) visit(target)
        return result
    }
    fun remove(root: File, file: File) { inspect(root,file).forEach { check(!it.exists() || it.delete()) { "Could not remove ${it.name}." } } }
}
