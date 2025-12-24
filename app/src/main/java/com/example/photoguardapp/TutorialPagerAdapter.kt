package com.example.photoguardapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TutorialPagerAdapter(
    private val pages: List<TutorialActivity.TutorialPage>
) : RecyclerView.Adapter<TutorialPagerAdapter.TutorialPageViewHolder>() {
    
    class TutorialPageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val illustration: ImageView = view.findViewById(R.id.illustration)
        val title: TextView = view.findViewById(R.id.title)
        val description: TextView = view.findViewById(R.id.description)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TutorialPageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.fragment_tutorial_page, parent, false)
        return TutorialPageViewHolder(view)
    }
    
    override fun onBindViewHolder(holder: TutorialPageViewHolder, position: Int) {
        val page = pages[position]
        holder.illustration.setImageResource(page.illustrationRes)
        holder.title.text = page.title
        holder.description.text = page.description
    }
    
    override fun getItemCount(): Int = pages.size
}

