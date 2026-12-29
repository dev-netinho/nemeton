import * as THREE from "three";

export interface AtmosphereHandle {
  readonly group: THREE.Group;
  update(elapsed: number, cursorX: number, cursorY: number): void;
  dispose(): void;
}

const BEACON_VERTEX = `
  varying vec2 vUv;
  varying vec3 vNormal;
  varying vec3 vViewPos;
  varying float vWorldY;
  void main() {
    vUv = uv;
    vNormal = normalize(normalMatrix * normal);
    vec4 worldPos = modelMatrix * vec4(position, 1.0);
    vWorldY = worldPos.y;
    vec4 mvPos = viewMatrix * worldPos;
    vViewPos = -mvPos.xyz;
    gl_Position = projectionMatrix * mvPos;
  }
`;

const BEACON_FRAGMENT = `
  uniform float uTime;
  varying vec2 vUv;
  varying vec3 vNormal;
  varying vec3 vViewPos;
  varying float vWorldY;

  void main() {
    vec3 viewDir = normalize(vViewPos);
    float edge = pow(abs(dot(normalize(vNormal), viewDir)), 1.5);

    vec3 cyan = vec3(0.26, 0.92, 1.0);
    vec3 amethyst = vec3(0.68, 0.36, 1.0);
    vec3 softCore = vec3(0.90, 0.94, 1.0);

    float heightGrad = smoothstep(46.0, 78.0, vWorldY);
    vec3 baseColor = mix(cyan, amethyst, heightGrad);

    float streamA = sin(vWorldY * 0.24 - uTime * 3.0) * 0.5 + 0.5;
    float streamB = sin(vWorldY * 0.55 - uTime * 5.2 + vUv.x * 6.2831) * 0.5 + 0.5;
    float pulse = 0.88 + 0.12 * (streamA * 0.65 + streamB * 0.35);

    float coreMask = smoothstep(0.68, 0.98, edge);
    vec3 col = mix(baseColor, softCore, coreMask * 0.42) * pulse;
    float alpha = edge * 0.92;

    gl_FragColor = vec4(col, alpha);
  }
`;

const SPORE_VERTEX = `
  attribute float aSize;
  attribute float aPhase;
  uniform float uTime;
  uniform vec2 uCursor;
  varying vec3 vColor;
  varying float vAlpha;

  void main() {
    vColor = color;
    vec3 p = position;
    p.y += mod(uTime * 1.35 + aPhase * 18.0, 96.0) - 48.0;
    p.x += sin(uTime * 0.55 + aPhase * 6.28) * 1.6 + uCursor.x * 4.2;
    p.z += cos(uTime * 0.48 + aPhase * 6.28) * 1.6 - uCursor.y * 2.8;

    vec4 mvPos = modelViewMatrix * vec4(p, 1.0);
    gl_Position = projectionMatrix * mvPos;
    gl_PointSize = aSize * (290.0 / max(18.0, -mvPos.z));
    vAlpha = 0.35 + 0.55 * (0.5 + 0.5 * sin(uTime * 1.9 + aPhase * 12.0));
  }
`;

const SPORE_FRAGMENT = `
  varying vec3 vColor;
  varying float vAlpha;

  void main() {
    vec2 uv = gl_PointCoord - vec2(0.5);
    float d = length(uv);
    if (d > 0.5) discard;
    float glow = pow(1.0 - d * 2.0, 2.0);
    gl_FragColor = vec4(vColor, glow * vAlpha);
  }
`;

export function createAtmosphere(): AtmosphereHandle {
  const group = new THREE.Group();
  group.name = "CelestialAtmosphere";
  const disposables: Array<{ dispose: () => void }> = [];

  const beamUniforms = {
    uTime: { value: 0 },
  };

  const beamGeo = new THREE.CylinderGeometry(2.5, 2.7, 220, 32, 1, true);
  const beamMat = new THREE.ShaderMaterial({
    vertexShader: BEACON_VERTEX,
    fragmentShader: BEACON_FRAGMENT,
    uniforms: beamUniforms,
    transparent: true,
    depthWrite: false,
    blending: THREE.NormalBlending,
    side: THREE.DoubleSide,
  });
  disposables.push(beamGeo, beamMat);

  const mainBeam = new THREE.Mesh(beamGeo, beamMat);
  mainBeam.position.set(0.5, 124, 0.5);
  group.add(mainBeam);

  const heartGeo = new THREE.OctahedronGeometry(3.8, 0);
  const heartMat = new THREE.MeshStandardMaterial({
    color: 0xc682ff,
    emissive: 0x9042ff,
    emissiveIntensity: 1.95,
    roughness: 0.1,
    metalness: 0.2,
    flatShading: true,
  });
  const crystalHeart = new THREE.Mesh(heartGeo, heartMat);
  crystalHeart.position.set(0.5, 17.8, 3.8);
  crystalHeart.scale.set(0.95, 1.6, 0.95);
  group.add(crystalHeart);

  const heartGlowGeo = new THREE.OctahedronGeometry(5.0, 0);
  const heartGlowMat = new THREE.MeshBasicMaterial({
    color: 0xa65eff,
    transparent: true,
    opacity: 0.28,
    blending: THREE.AdditiveBlending,
    depthWrite: false,
  });
  const heartGlow = new THREE.Mesh(heartGlowGeo, heartGlowMat);
  heartGlow.position.copy(crystalHeart.position);
  heartGlow.scale.set(1.0, 1.65, 1.0);
  group.add(heartGlow);
  disposables.push(heartGeo, heartMat, heartGlowGeo, heartGlowMat);

  const sporeCount = 780;
  const positions = new Float32Array(sporeCount * 3);
  const colors = new Float32Array(sporeCount * 3);
  const sizes = new Float32Array(sporeCount);
  const phases = new Float32Array(sporeCount);

  const palette = [
    new THREE.Color(0x5be7ff),
    new THREE.Color(0xa370ff),
    new THREE.Color(0xe0be7c),
    new THREE.Color(0xf4b259),
    new THREE.Color(0xd8e4ff),
  ];

  let seed = 42191;
  const rand = (): number => {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed / 4294967296;
  };

  for (let i = 0; i < sporeCount; i += 1) {
    const radius = 14 + rand() * 145;
    const angle = rand() * Math.PI * 2;
    positions[i * 3] = Math.cos(angle) * radius;
    positions[i * 3 + 1] = (rand() - 0.35) * 90;
    positions[i * 3 + 2] = Math.sin(angle) * radius;

    const col = palette[Math.floor(rand() * palette.length)] ?? palette[0]!;
    colors[i * 3] = col.r;
    colors[i * 3 + 1] = col.g;
    colors[i * 3 + 2] = col.b;

    sizes[i] = 1.4 + rand() * 3.1;
    phases[i] = rand();
  }

  const sporeGeo = new THREE.BufferGeometry();
  sporeGeo.setAttribute("position", new THREE.BufferAttribute(positions, 3));
  sporeGeo.setAttribute("color", new THREE.BufferAttribute(colors, 3));
  sporeGeo.setAttribute("aSize", new THREE.BufferAttribute(sizes, 1));
  sporeGeo.setAttribute("aPhase", new THREE.BufferAttribute(phases, 1));

  const sporeUniforms = {
    uTime: { value: 0 },
    uCursor: { value: new THREE.Vector2(0, 0) },
  };

  const sporeMat = new THREE.ShaderMaterial({
    vertexShader: SPORE_VERTEX,
    fragmentShader: SPORE_FRAGMENT,
    uniforms: sporeUniforms,
    vertexColors: true,
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
  });
  const spores = new THREE.Points(sporeGeo, sporeMat);
  group.add(spores);
  disposables.push(sporeGeo, sporeMat);

  return {
    group,
    update(elapsed: number, cursorX: number, cursorY: number): void {
      beamUniforms.uTime.value = elapsed;
      sporeUniforms.uTime.value = elapsed;
      sporeUniforms.uCursor.value.set(cursorX, cursorY);

      crystalHeart.rotation.y = elapsed * 0.72;
      heartGlow.rotation.y = -elapsed * 0.45;
      const yOff = 17.8 + Math.sin(elapsed * 2.1) * 0.45;
      crystalHeart.position.y = yOff;
      heartGlow.position.y = yOff;
      heartMat.emissiveIntensity = 1.75 + Math.sin(elapsed * 2.8) * 0.35;
    },
    dispose(): void {
      for (const d of disposables) {
        d.dispose();
      }
    },
  };
}
