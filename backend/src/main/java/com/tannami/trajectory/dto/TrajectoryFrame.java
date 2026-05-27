package com.tannami.trajectory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrajectoryFrame {
    private int frameIndex;
    private double time;
    private List<double[]> coordinates;
    private double boxSize;
}
