package com.inf.earth.math;

public class Spherical {

    private final SimplexNoise noiseMain;
    private final SimplexNoise noiseWarpX;
    private final SimplexNoise noiseWarpY;
    private final SimplexNoise noiseWarpZ;

    public Spherical(long seed, double kernelRadius) {
        this.noiseMain = new SimplexNoise(seed, kernelRadius);
        this.noiseWarpX = new SimplexNoise(seed + 1119, kernelRadius);
        this.noiseWarpY = new SimplexNoise(seed + 0621, kernelRadius);
        this.noiseWarpZ = new SimplexNoise(seed + 0xDEAD, kernelRadius);
    }

    public double spherical(
            double x,
            double y,
            double z,
            double frequency) {
        double length = Math.sqrt(x * x + y * y + z * z);
        double lx = x / length;
        double ly = y / length;
        double lz = z / length;
        return noiseMain.simplex3d(
                lx * frequency,
                ly * frequency,
                lz * frequency);
    }

    public double warpedSpherical(
            double x,
            double y,
            double z,
            double warpFreq,
            double warpStrength,
            double noiseFreq) {
        double length = Math.sqrt(x * x + y * y + z * z);
        double lx = x / length;
        double ly = y / length;
        double lz = z / length;

        double dx = noiseWarpX.simplex3d(
                lx * warpFreq,
                ly * warpFreq,
                lz * warpFreq) * warpStrength;
        double dy = noiseWarpY.simplex3d(
                lx * warpFreq,
                ly * warpFreq,
                lz * warpFreq) * warpStrength;
        double dz = noiseWarpZ.simplex3d(
                lx * warpFreq,
                ly * warpFreq,
                lz * warpFreq) * warpStrength;

        double wx = lx + dx;
        double wy = ly + dy;
        double wz = lz + dz;
        double wLen = Math.sqrt(wx * wx + wy * wy + wz * wz);
        wx /= wLen;
        wy /= wLen;
        wz /= wLen;

        return noiseMain.simplex3d(
                wx * noiseFreq,
                wy * noiseFreq,
                wz * noiseFreq);
    }

    /**
     * 球面分形布朗运动 (Fractal Brownian Motion)
     *
     * @param x,         y, z 单位球面上的点
     * @param baseFreq   基础频率
     * @param octaves    倍频数
     * @param lacunarity 频率倍增因子
     * @param gain       振幅衰减因子
     * @return 归一化到约 [-1, 1] 的细节噪声值
     */
    public double fbm(
            double x,
            double y,
            double z,
            double baseFreq,
            int octaves,
            double lacunarity,
            double gain) {
        double value = 0.0;
        double amplitude = 1.0;
        double frequency = baseFreq;
        double maxValue = 0.0;

        for (int i = 0; i < octaves; i++) {
            value += amplitude * spherical(x, y, z, frequency);
            maxValue += amplitude;
            frequency *= lacunarity;
            amplitude *= gain;
        }
        return value / maxValue;
    }

    /**
     * 使用分形布朗运动进行域扭曲的球面噪声
     * 
     * @param warpBaseFreq   扭曲的基础频率
     * @param warpOctaves    扭曲的倍频数
     * @param warpLacunarity 扭曲频率倍增因子
     * @param warpGain       扭曲振幅衰减因子
     * @param warpStrength   扭曲总强度
     * @param noiseFreq      最终噪声频率
     */
    public double warpedSphericalFbm(
            double x,
            double y,
            double z,
            double warpBaseFreq,
            int warpOctaves,
            double warpLacunarity,
            double warpGain,
            double warpStrength,
            double noiseFreq) {
        double length = Math.sqrt(x * x + y * y + z * z);
        double lx = x / length, ly = y / length, lz = z / length;

        double dx = fbm(lx, ly, lz, warpBaseFreq, warpOctaves, warpLacunarity, warpGain) * warpStrength;
        double dy = fbm(lx, ly, lz, warpBaseFreq + 0.5, warpOctaves, warpLacunarity, warpGain) * warpStrength;
        double dz = fbm(lx, ly, lz, warpBaseFreq + 1.0, warpOctaves, warpLacunarity, warpGain) * warpStrength;

        double wx = lx + dx;
        double wy = ly + dy;
        double wz = lz + dz;
        double wLen = Math.sqrt(wx * wx + wy * wy + wz * wz);
        wx /= wLen;
        wy /= wLen;
        wz /= wLen;

        return spherical(wx, wy, wz, noiseFreq);
    }

    public double ridgedFbm(
            double x,
            double y,
            double z,
            double baseFreq,
            int octaves,
            double lacunarity,
            double gain) {
        double value = 0.0;
        double amplitude = 1.0;
        double frequency = baseFreq;
        double maxValue = 0.0;
        double prev = 1.0;

        for (int i = 0; i < octaves; i++) {
            double n = Math.abs(spherical(x, y, z, frequency));
            n = 1.0 - n; // 反转，使峰值尖锐
            n = n * n; // 平方，进一步锐化
            n *= prev; // 依据前一个倍频加权，保持谷底
            prev = n;
            value += amplitude * n;
            maxValue += amplitude;
            frequency *= lacunarity;
            amplitude *= gain;
        }
        return value / maxValue;
    }

}
