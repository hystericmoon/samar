/* The grainy light behind the first screen. Made with Paper Shaders (Apache-2.0).
   Build: npm i @paper-design/shaders@0.0.84 esbuild && npx esbuild grain.src.js --bundle --minify --format=esm --legal-comments=none --outfile=grain.js
   Without WebGL 2 nothing happens, and the flat ground stays. */
import {
  ShaderMount, grainGradientFragmentShader, GrainGradientShapes, getShaderColorFromString, getShaderNoiseTexture, ShaderFitOptions
} from '@paper-design/shaders';

const MOVE = 4000; // The light moves for 4 seconds and then rests: no battery use, and no pause button needed.

export async function grain(box) {
  const ink = getComputedStyle(box), colour = n => getShaderColorFromString(ink.getPropertyValue('--' + n).trim());
  const colours = () => ({ u_colorBack: colour('night'), u_colors: ['deep', 'wire', 'lime'].map(colour) });
  const u_noiseTexture = getShaderNoiseTexture();
  await u_noiseTexture.decode();
  const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const light = new ShaderMount(box, grainGradientFragmentShader, {
    ...colours(), u_colorsCount: 3, u_noiseTexture, u_noise: .4, u_softness: 1, u_intensity: .4,
    u_shape: GrainGradientShapes.wave, u_fit: ShaderFitOptions.none, u_scale: 3, u_rotation: -24, u_offsetX: 0, u_offsetY: .3,
    u_originX: .5, u_originY: .5, u_worldWidth: 0, u_worldHeight: 0
  }, { preserveDrawingBuffer: true }, 0, calm ? 20000 : 17333, 1, 3e6);
  box.classList.add('on');
  if (!calm) {
    const start = performance.now();
    const slow = now => { const left = Math.max(0, 1 - (now - start) / MOVE); light.setSpeed(2 * left * left); if (left) requestAnimationFrame(slow); };
    requestAnimationFrame(slow);
  }
  return () => light.setUniforms(colours()); // call this after the theme changes
}
