package com.tannami.trajectory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrajectoryMetadata {
    private String fileName;
    private long fileSize;
    private int numFrames;
    private int numAtoms;
    private double totalTime;
    private double timeStep;
}
