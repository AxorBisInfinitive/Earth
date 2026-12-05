package com.inf.earth.tectonic;

import com.inf.earth.math.Spherical;
import com.inf.earth.math.HeightFunction;

public class FbmDetailFunction implements HeightFunction {

    private final Spherical spherical;
    private final HeightFunction landMask;
    private final double baseFreq;
    private final int octaves;
    private final double lacunarity;
    private final double gain;
    private final double amplitude;
    private final double shoreTransition;

    /**
     * @param spherical       球面 simplex3d 噪声。
     * 
     * @param landMask        海陆基底函数。
     *                        提供当前点的基础高度。
     *                        作为遮罩生成器，在海平面附近平滑过渡。
     * 
     * @param baseFreq        细节噪声的基础频率。
     *                        频率越高，细节越细密。
     * 
     * @param octaves         分形迭代次数。
     *                        细节噪声的自相似层数。
     * 
     * @param lacunarity      频率倍增因子。
     *                        相邻细节层之间的频率间隔。
     *                        标准：{@code 2.0}
     * 
     * @param gain            振幅衰减因子。
     *                        控制细节噪声随频率升高而衰减的速度。
     *                        即微小细节的强度。
     *                        标准：{@code 0.5}
     * 
     * @param amplitude       细节噪声的总振幅。
     *                        细节噪声能造成的最大高度变化。
     * 
     * @param shoreTransition 海岸融合宽度。
     *                        在海平面上下多宽的范围内逐渐引入或移除细节噪声。
     */
    public FbmDetailFunction(
            Spherical spherical,
            HeightFunction landMask,
            double baseFreq,
            int octaves,
            double lacunarity,
            double gain,
            double amplitude,
            double shoreTransition) {
        this.spherical = spherical;
        this.landMask = landMask;
        this.baseFreq = baseFreq;
        this.octaves = octaves;
        this.lacunarity = lacunarity;
        this.gain = gain;
        this.amplitude = amplitude;
        this.shoreTransition = shoreTransition;
    }

    @Override
    public double evaluate(double x, double y, double z) {
        double base = landMask.evaluate(x, y, z);
        if (octaves == 0 || amplitude == 0.0) {
            return base;
        }
        double landFactor = coastBlend(base);
        double detail = spherical.fbm(x, y, z, baseFreq, octaves, lacunarity, gain);
        return base + detail * landFactor * amplitude;
    }

    private double coastBlend(double base) {
        // Normalize against the half-width before doubling it could overflow.
        double normalized = Double.isFinite(shoreTransition)
                ? 0.5 + 0.5 * (base / shoreTransition)
                : (base + shoreTransition) / (2.0 * shoreTransition);
        double t = Math.max(0.0, Math.min(normalized, 1.0));
        return t * t * (3 - 2 * t);
    }
}
