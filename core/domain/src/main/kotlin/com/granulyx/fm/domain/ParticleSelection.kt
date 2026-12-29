package com.granulyx.fm.domain

import com.granulyx.fm.model.Point2

object ParticleSelection {
    fun contains(point: Point2, contour: List<Point2>): Boolean {
        if(contour.size < 3) return false
        var inside = false; var j = contour.lastIndex
        for(i in contour.indices) {
            val a = contour[i]; val b = contour[j]
            if((a.y > point.y) != (b.y > point.y) && point.x < (b.x-a.x)*(point.y-a.y)/(b.y-a.y)+a.x) inside = !inside
            j = i
        }
        return inside
    }
}
