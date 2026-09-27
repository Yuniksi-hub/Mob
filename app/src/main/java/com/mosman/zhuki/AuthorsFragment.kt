package com.mosman.zhuki

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.fragment.app.Fragment

data class Author(val name: String, val photoRes: Int)

class AuthorAdapter(context: Context, authors: List<Author>) :
    ArrayAdapter<Author>(context, 0, authors) {

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.row_author, parent, false)
        val author = getItem(position)!!
        view.findViewById<ImageView>(R.id.imagePhoto).setImageResource(author.photoRes)
        view.findViewById<TextView>(R.id.textName).text = author.name
        return view
    }
}

class AuthorsFragment : Fragment(R.layout.fragment_authors) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val authors = listOf(
            Author("Руслан Мосман, ИП-313", R.drawable.photo_ruslan)
        )

        view.findViewById<ListView>(R.id.listAuthors).adapter =
            AuthorAdapter(requireContext(), authors)
    }
}