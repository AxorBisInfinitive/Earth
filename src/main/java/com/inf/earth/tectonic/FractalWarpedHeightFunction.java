package com.inf.earth.tectonic;

import com.inf.earth.math.Spherical;
import com.inf.earth.math.HeightFunction;

public class FractalWarpedHeightFunction implements HeightFunction {
    private final Spherical spherical;
    private final double warpBaseFreq;
    private final int warpOctaves;
    private final double warpLacunarity;
    private final double warpGain;
    private final double warpStrength;
    private final double noiseFreq;
    private final double seaLevelNoise;
    private final double transition;
    private final double oceanDepth;
    private final double landMax;

    /**
     * @param spherical      球面 simplex3d 噪声。
     * 
     * @param warpBaseFreq   扭曲场在球面上的空间频率。
     *                       频率高时通常会出现密集的锯齿。
     * 
     * @param warpOctaves    扭曲的倍频层数。
     *                       每增加一层，
     *                       频率乘以 {@code warpLacunarity}，
     *                       振幅乘以 {@code warpGain}。
     *                       层数深时通常出现自相似的分形结构。
     * 
     * @param warpLacunarity 频率倍增因子。
     *                       控制两层扭曲间频率的差异。
     *                       值高时可能出现怪异效果。
     *                       标准选择：{@code 2.0}，接近自然界分形维数。
     * 
     * @param warpGain       振幅衰减因子。
     *                       小尺度扭曲相较于大尺度扭曲的强度。
     *                       值越小，细节越微弱，边缘越平滑。
     *                       标准选择：{@code 0.5}，标准分形行为。
     * 
     * @param warpStrength   扭曲总强度。
     *                       采样点被推离原始位置的最大角度，
     *                       数值直接对应球面弧度的偏移量。
     *                       控制扭曲强度。
     *                       单位：弧度。
     * 
     * 
     * 
     * @param noiseFreq      主噪声的基础频率。
     *                       噪声场的密度。
     *                       基础频率越高，
     *                       球面上出现的波峰和波谷越多。
     * 
     * @param seaLevelNoise  切割噪声场的水平面。
     *                       低于 {@code seaLevelNoise} 的位置为海洋，
     *                       高于 {@code seaLevelNoise} 的位置为陆地。
     * 
     * @param transition     海岸过渡带宽度。
     *                       海岸线从深海转变为陆地的速率。
     *                       值越大，海岸越平缓。
     * 
     * @param oceanDepth     海洋最深处的高度。
     *                       通常为负值。
     * @param landMax        陆地最高处的高度。
     *                       通常为正值。
     */
    public FractalWarpedHeightFunction(
            Spherical spherical,
            double warpBaseFreq,
            int warpOctaves,
            double warpLacunarity,
            double warpGain,
            double warpStrength,
            double noiseFreq,
            double seaLevelNoise,
            double transition,
            double oceanDepth,
            double landMax) {
        this.spherical = spherical;
        this.warpBaseFreq = warpBaseFreq;
        this.warpOctaves = warpOctaves;
        this.warpLacunarity = warpLacunarity;
        this.warpGain = warpGain;
        this.warpStrength = warpStrength;
        this.noiseFreq = noiseFreq;
        this.seaLevelNoise = seaLevelNoise;
        this.transition = transition;
        this.oceanDepth = oceanDepth;
        this.landMax = landMax;
    }

    @Override
    public double evaluate(double x, double y, double z) {
        double raw = spherical.warpedSphericalFbm(
                x, y, z,
                warpBaseFreq, warpOctaves,
                warpLacunarity, warpGain,
                warpStrength, noiseFreq);
        double t = coastBlend(raw);
        if (oceanDepth <= 0.0 && landMax >= 0.0) {
            // Scale each side separately so seaLevelNoise still maps to zero with asymmetric bounds.
            return t < 0.5 ? oceanDepth * (1.0 - 2.0 * t) : landMax * (2.0 * t - 1.0);
        }
        return (1.0 - t) * oceanDepth + t * landMax;
    }

    private double coastBlend(double raw) {
        double normalized;
        if (transition > 0.0 && Double.isFinite(transition)) {
            // Subtract the center first so a positive width cannot disappear when both endpoints round to it.
            normalized = 0.5 + 0.5 * ((raw - seaLevelNoise) / transition);
        } else {
            double lower = seaLevelNoise - transition;
            double upper = seaLevelNoise + transition;
            normalized = (raw - lower) / (upper - lower);
        }
        double t = Math.max(0.0, Math.min(normalized, 1.0));
        return t * t * (3 - 2 * t);
    }
}
