package com.theslarty.ocho

class Song {
    var id: Int = -1
    var title: String?
    var filename: String

    constructor(title: String?, filename: String) {
//        this.id = id
        this.title = title
        this.filename = filename
    }

    constructor(id: Int, title: String?, filename: String) {
        this.id = id
        this.title = title
        this.filename = filename
    }
}
