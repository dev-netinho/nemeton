import * as THREE from "three";
import { SANCTUARY_VOXELS_B64 } from "../data/sanctuaryVoxelsData";

interface PaletteEntry {
  readonly color: number;
  readonly bucket: "opaque" | "warm" | "crystal" | "water";
}

const PALETTE: readonly PaletteEntry[] = [
  { color: 0x558d4b, bucket: "opaque" },
  { color: 0x4f7f3d, bucket: "opaque" },
  { color: 0x6f5037, bucket: "opaque" },
  { color: 0x707988, bucket: "opaque" },
  { color: 0x8690a0, bucket: "opaque" },
  { color: 0x657d6c, bucket: "opaque" },
  { color: 0x3b4456, bucket: "opaque" },
  { color: 0x523928, bucket: "opaque" },
  { color: 0x795538, bucket: "opaque" },
  { color: 0x3e753c, bucket: "opaque" },
  { color: 0x2f5f32, bucket: "opaque" },
  { color: 0x558c44, bucket: "opaque" },
  { color: 0x8476a0, bucket: "opaque" },
  { color: 0x335d45, bucket: "opaque" },
  { color: 0xdfd4bf, bucket: "opaque" },
  { color: 0x323b50, bucket: "opaque" },
  { color: 0x66442c, bucket: "opaque" },
  { color: 0xb784ff, bucket: "crystal" },
  { color: 0x6ae9ff, bucket: "crystal" },
  { color: 0xffe48c, bucket: "warm" },
  { color: 0xffc652, bucket: "warm" },
  { color: 0xc88cff, bucket: "crystal" },
  { color: 0x2c78a8, bucket: "water" },
  { color: 0x57bf68, bucket: "opaque" },
  { color: 0xe4c27c, bucket: "opaque" },
  { color: 0xc9524d, bucket: "opaque" },
  { color: 0x55c9e8, bucket: "opaque" },
  { color: 0x9b64e8, bucket: "opaque" },
  { color: 0xe28d62, bucket: "opaque" },
  { color: 0x98a6bc, bucket: "opaque" },
  { color: 0x6cecff, bucket: "crystal" },
];

interface FaceDef {
  readonly dir: readonly [number, number, number];
  readonly corners: readonly (readonly [number, number, number])[];
  readonly shade: number;
}

const FACES: readonly FaceDef[] = [
  {
    dir: [0, 1, 0],
    corners: [[0, 1, 1], [1, 1, 1], [1, 1, 0], [0, 1, 0]],
    shade: 1.05,
  },
  {
    dir: [0, -1, 0],
    corners: [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]],
    shade: 0.62,
  },
  {
    dir: [1, 0, 0],
    corners: [[1, 0, 1], [1, 0, 0], [1, 1, 0], [1, 1, 1]],
    shade: 0.87,
  },
  {
    dir: [-1, 0, 0],
    corners: [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]],
    shade: 0.81,
  },
  {
    dir: [0, 0, 1],
    corners: [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]],
    shade: 0.94,
  },
  {
    dir: [0, 0, -1],
    corners: [[1, 0, 0], [0, 0, 0], [0, 1, 0], [1, 1, 0]],
    shade: 0.89,
  },
];

const AO_CURVE = [1.0, 0.82, 0.64, 0.48] as const;

interface MeshAccumulator {
  positions: number[];
  normals: number[];
  colors: number[];
  indices: number[];
}

function createAccumulator(): MeshAccumulator {
  return { positions: [], normals: [], colors: [], indices: [] };
}

function hashColorJitter(x: number, y: number, z: number): number {
  let h = Math.imul(x, 374761393) ^ Math.imul(y, 668265263) ^ Math.imul(z, 2147483647);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  const v = ((h ^ (h >>> 16)) & 0xff) / 255;
  return 0.92 + v * 0.16;
}

function buildGeometry(acc: MeshAccumulator): THREE.BufferGeometry {
  const geom = new THREE.BufferGeometry();
  geom.setAttribute("position", new THREE.Float32BufferAttribute(acc.positions, 3));
  geom.setAttribute("normal", new THREE.Float32BufferAttribute(acc.normals, 3));
  geom.setAttribute("color", new THREE.Float32BufferAttribute(acc.colors, 3));
  geom.setIndex(acc.indices);
  geom.computeBoundingSphere();
  return geom;
}

function decodeBase64ToBytes(b64: string): Uint8Array {
  const binary = window.atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

export function buildSanctuaryVoxels(): THREE.Group {
  const bytes = decodeBase64ToBytes(SANCTUARY_VOXELS_B64);
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const count = view.getUint32(0, true);

  const xs = new Int8Array(count);
  const ys = new Int8Array(count);
  const zs = new Int8Array(count);
  const mats = new Uint8Array(count);
  const shapes = new Uint8Array(count);

  const minX = -52;
  const minY = -10;
  const minZ = -48;
  const sizeX = 105;
  const sizeY = 90;
  const sizeZ = 97;
  const occ = new Uint8Array(sizeX * sizeY * sizeZ);

  const idxOf = (x: number, y: number, z: number): number => {
    const ix = x - minX;
    const iy = y - minY;
    const iz = z - minZ;
    if (ix < 0 || ix >= sizeX || iy < 0 || iy >= sizeY || iz < 0 || iz >= sizeZ) {
      return -1;
    }
    return (iy * sizeZ + iz) * sizeX + ix;
  };

  for (let i = 0; i < count; i += 1) {
    const off = 4 + i * 4;
    const x = view.getInt8(off);
    const y = view.getInt8(off + 1);
    const z = view.getInt8(off + 2);
    const packed = view.getUint8(off + 3);
    const mat = packed & 0x3f;
    const shp = (packed >> 6) & 0x03;

    xs[i] = x;
    ys[i] = y;
    zs[i] = z;
    mats[i] = mat;
    shapes[i] = shp;

    if (shp === 0 && mat !== 22) {
      const idx = idxOf(x, y, z);
      if (idx >= 0) {
        occ[idx] = 1;
      }
    }
  }

  const isSolid = (x: number, y: number, z: number): number => {
    const idx = idxOf(x, y, z);
    return idx >= 0 ? (occ[idx] ?? 0) : 0;
  };

  const buckets = {
    opaque: createAccumulator(),
    warm: createAccumulator(),
    crystal: createAccumulator(),
    water: createAccumulator(),
  };

  const scratchColor = new THREE.Color();

  for (let i = 0; i < count; i += 1) {
    const x = xs[i] ?? 0;
    const y = ys[i] ?? 0;
    const z = zs[i] ?? 0;
    const matId = mats[i] ?? 4;
    const shp = shapes[i] ?? 0;
    const entry = PALETTE[matId] ?? PALETTE[4]!;
    const acc = buckets[entry.bucket];

    scratchColor.setHex(entry.color);
    const jitter = entry.bucket === "opaque" ? hashColorJitter(x, y, z) : 1.0;

    let sx = 1.0;
    let sy = 1.0;
    let sz = 1.0;
    let ox = 0.0;
    let oy = 0.0;
    let oz = 0.0;

    if (shp === 1) {
      sy = 0.52;
    } else if (shp === 2) {
      sx = 0.44;
      sy = 0.68;
      sz = 0.44;
      ox = 0.28;
      oy = 0.05;
      oz = 0.28;
    } else if (shp === 3) {
      sy = entry.bucket === "water" ? 0.85 : 0.14;
    }

    for (const face of FACES) {
      const [dx, dy, dz] = face.dir;
      if (shp === 0 && entry.bucket !== "water" && isSolid(x + dx, y + dy, z + dz) === 1) {
        continue;
      }

      const baseVertex = acc.positions.length / 3;
      const aoValues: number[] = [];

      for (const corner of face.corners) {
        const [cx, cy, cz] = corner;
        acc.positions.push(x + ox + cx * sx, y + oy + cy * sy, z + oz + cz * sz);
        acc.normals.push(dx, dy, dz);

        let aoFactor = 1.0;
        if (entry.bucket === "opaque" && shp === 0) {
          const sxStep = cx === 0 ? -1 : 1;
          const syStep = cy === 0 ? -1 : 1;
          const szStep = cz === 0 ? -1 : 1;
          let occCount = 0;

          if (dy !== 0) {
            const s1 = isSolid(x + sxStep, y + dy, z);
            const s2 = isSolid(x, y + dy, z + szStep);
            const c = s1 && s2 ? 1 : isSolid(x + sxStep, y + dy, z + szStep);
            occCount = s1 + s2 + c;
          } else if (dx !== 0) {
            const s1 = isSolid(x + dx, y + syStep, z);
            const s2 = isSolid(x + dx, y, z + szStep);
            const c = s1 && s2 ? 1 : isSolid(x + dx, y + syStep, z + szStep);
            occCount = s1 + s2 + c;
          } else {
            const s1 = isSolid(x + sxStep, y, z + dz);
            const s2 = isSolid(x, y + syStep, z + dz);
            const c = s1 && s2 ? 1 : isSolid(x + sxStep, y + syStep, z + dz);
            occCount = s1 + s2 + c;
          }
          aoFactor = AO_CURVE[occCount] ?? 0.48;
        }

        aoValues.push(aoFactor);
        const lum = entry.bucket === "opaque" ? face.shade * jitter * aoFactor : face.shade;
        acc.colors.push(
          Math.min(1, scratchColor.r * lum),
          Math.min(1, scratchColor.g * lum),
          Math.min(1, scratchColor.b * lum),
        );
      }

      if ((aoValues[0] ?? 1) + (aoValues[2] ?? 1) < (aoValues[1] ?? 1) + (aoValues[3] ?? 1)) {
        acc.indices.push(
          baseVertex + 1, baseVertex + 2, baseVertex + 3,
          baseVertex + 1, baseVertex + 3, baseVertex,
        );
      } else {
        acc.indices.push(
          baseVertex, baseVertex + 1, baseVertex + 2,
          baseVertex, baseVertex + 2, baseVertex + 3,
        );
      }
    }
  }

  const group = new THREE.Group();
  group.name = "SanctuaryVoxels";

  const opaqueMesh = new THREE.Mesh(
    buildGeometry(buckets.opaque),
    new THREE.MeshStandardMaterial({
      vertexColors: true,
      roughness: 0.88,
      metalness: 0.05,
    }),
  );
  opaqueMesh.castShadow = false;
  opaqueMesh.receiveShadow = false;
  group.add(opaqueMesh);

  const warmMesh = new THREE.Mesh(
    buildGeometry(buckets.warm),
    new THREE.MeshBasicMaterial({
      vertexColors: true,
      toneMapped: false,
    }),
  );
  group.add(warmMesh);

  const crystalMesh = new THREE.Mesh(
    buildGeometry(buckets.crystal),
    new THREE.MeshBasicMaterial({
      vertexColors: true,
      toneMapped: false,
    }),
  );
  group.add(crystalMesh);

  if (buckets.water.positions.length > 0) {
    const waterMesh = new THREE.Mesh(
      buildGeometry(buckets.water),
      new THREE.MeshStandardMaterial({
        vertexColors: true,
        transparent: true,
        opacity: 0.78,
        roughness: 0.18,
        metalness: 0.2,
      }),
    );
    group.add(waterMesh);
  }

  return group;
}
