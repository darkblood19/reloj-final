package com.example.myapplication

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import com.example.myapplication.databinding.FragmentFirstBinding
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.data.AppDatabase
import kotlinx.coroutines.launch

/**
 * A simple [Fragment] subclass as the default destination in the navigation.
 */
class FirstFragment : Fragment() {

    private var _binding: FragmentFirstBinding? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        _binding = FragmentFirstBinding.inflate(inflater, container, false)
        return binding.root

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.buttonFirst.setOnClickListener {
            findNavController().navigate(R.id.action_FirstFragment_to_SecondFragment)
        }

        val database = AppDatabase.getDatabase(requireContext())
        viewLifecycleOwner.lifecycleScope.launch {
            database.sensorDao().getAllReadings().collect { readings ->
                val count = readings.size
                binding.textviewReadings.text = "QUEUED RECORDS: $count"
                
                if (readings.isNotEmpty()) {
                    val last = readings.last()
                    binding.tvRealtimeData.text = "LATEST: ${last.sensorName}\nVALUE: ${String.format("%.2f", last.value)}\nTIME: ${last.timestamp}"
                    binding.statusIndicator.backgroundTintList = android.content.res.ColorStateList.valueOf(
                        resources.getColor(R.color.secondary, null)
                    )
                    binding.tvConnectionStatus.text = "SYSTEM ACTIVE"
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}