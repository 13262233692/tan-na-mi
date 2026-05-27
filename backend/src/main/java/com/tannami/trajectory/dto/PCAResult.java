package com.tannami.trajectory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PCAResult {
    private int numFrames;
    private int numAtoms;
    private int targetDimensions;
    private List<double[]> reducedData;
    private List<Double> explainedVariance;
    private double[] mean;
    private String algorithm;
}
