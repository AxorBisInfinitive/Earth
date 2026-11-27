package com.inf.earth.math;

@FunctionalInterface
public interface HeightFunction {
    double evaluate(double x, double y, double z);
}