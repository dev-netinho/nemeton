import * as THREE from "three";
import { SANCTUARY_VOXELS_B64 } from "../data/sanctuaryVoxelsData";
import {
  ATLAS_GRID,
  ATLAS_UV_CELL,
  ATLAS_UV_INSET,
  createMinecraftBlockAtlas,
  TILE,
  type TileIndex,
} from "./textures";

interface BlockVisual {
  readonly bucket: "opaque" | "warm" | "crystal" | "water";
  readonly top: TileIndex;
  readonly side: TileIndex;
  readonly bottom: TileIndex;
}

const BLOCK_VISUALS: readonly BlockVisual[] = [
  { bucket: "opaque", top: TILE.GRASS_TOP, side: TILE.GRASS_SIDE, bottom: TILE.DIRT },
  { bucket: "opaque", top: TILE.MOSS, side: TILE.MOSS, bottom: TILE.MOSS },
  { bucket: "opaque", top: TILE.DIRT, side: TILE.DIRT, bottom: TILE.DIRT },
  { bucket: "opaque", top: TILE.STONE, side: TILE.STONE, bottom: TILE.STONE },
  { bucket: "opaque", top: TILE.STONE_BRICKS, side: TILE.STONE_BRICKS, bottom: TILE.STONE_BRICKS },
  { bucket: "opaque", top: TILE.MOSSY_BRICKS, side: TILE.MOSSY_BRICKS, bottom: TILE.MOSSY_BRICKS },
  { bucket: "opaque", top: TILE.DEEPSLATE, side: TILE.DEEPSLATE, bottom: TILE.DEEPSLATE },
  { bucket: "opaque", top: TILE.DARK_OAK_TOP, side: TILE.DARK_OAK_BARK, bottom: TILE.DARK_OAK_TOP },
  { bucket: "opaque", top: TILE.SPRUCE_PLANKS, side: TILE.SPRUCE_PLANKS, bottom: TILE.SPRUCE_PLANKS },
  { bucket: "opaque", top: TILE.OAK_LEAVES, side: TILE.OAK_LEAVES, bottom: TILE.OAK_LEAVES },
  { bucket: "opaque", top: TILE.DARK_OAK_LEAVES, side: TILE.DARK_OAK_LEAVES, bottom: TILE.DARK_OAK_LEAVES },
  { bucket: "opaque", top: TILE.AZALEA_LEAVES, side: TILE.AZALEA_LEAVES, bottom: TILE.AZALEA_LEAVES },
  { bucket: "opaque", top: TILE.FLOWERING_LEAVES, side: TILE.FLOWERING_LEAVES, bottom: TILE.FLOWERING_LEAVES },
  { bucket: "opaque", top: TILE.SPRUCE_LEAVES, side: TILE.SPRUCE_LEAVES, bottom: TILE.SPRUCE_LEAVES },
  { bucket: "opaque", top: TILE.PLASTER, side: TILE.PLASTER, bottom: TILE.PLASTER },
  { bucket: "opaque", top: TILE.ROOF_SLATE, side: TILE.ROOF_SLATE, bottom: TILE.ROOF_SLATE },
  { bucket: "opaque", top: TILE.ROOF_TIMBER, side: TILE.ROOF_TIMBER, bottom: TILE.ROOF_TIMBER },
  { bucket: "crystal", top: TILE.CRYSTAL_AMETHYST, side: TILE.CRYSTAL_AMETHYST, bottom: TILE.CRYSTAL_AMETHYST },
  { bucket: "crystal", top: TILE.CRYSTAL_CYAN, side: TILE.CRYSTAL_CYAN, bottom: TILE.CRYSTAL_CYAN },
  { bucket: "warm", top: TILE.WARM_LANTERN, side: TILE.WARM_LANTERN, bottom: TILE.WARM_LANTERN },
  { bucket: "warm", top: TILE.WARM_WINDOW, side: TILE.WARM_WINDOW, bottom: TILE.WARM_WINDOW },
  { bucket: "crystal", top: TILE.ARCANE_WINDOW, side: TILE.ARCANE_WINDOW, bottom: TILE.ARCANE_WINDOW },
  { bucket: "water", top: TILE.WATER, side: TILE.WATER, bottom: TILE.WATER },
  { bucket: "opaque", top: TILE.WOOL_GREEN, side: TILE.WOOL_GREEN, bottom: TILE.WOOL_GREEN },
  { bucket: "opaque", top: TILE.WOOL_GOLD, side: TILE.WOOL_GOLD, bottom: TILE.WOOL_GOLD },
  { bucket: "opaque", top: TILE.WOOL_RED, side: TILE.WOOL_RED, bottom: TILE.WOOL_RED },
  { bucket: "opaque", top: TILE.WOOL_AQUA, side: TILE.WOOL_AQUA, bottom: TILE.WOOL_AQUA },
  { bucket: "opaque", top: TILE.WOOL_PURPLE, side: TILE.WOOL_PURPLE, bottom: TILE.WOOL_PURPLE },
  { bucket: "opaque", top: TILE.FLORA, side: TILE.FLORA, bottom: TILE.FLORA },
  { bucket: "opaque", top: TILE.IRON, side: TILE.IRON, bottom: TILE.IRON },
  { bucket: "crystal", top: TILE.SOUL_LANTERN, side: TILE.SOUL_LANTERN, bottom: TILE.SOUL_LANTERN },
];

interface FaceDef {
  readonly dir: readonly [number, number, number];
  readonly kind: "top" | "bottom" | "side";
  readonly corners: readonly (readonly [number, number, number])[];
  readonly uvs: readonly (readonly [number, number])[];
  readonly shade: number;
}

const FACES: readonly FaceDef[] = [
  {
    dir: [0, 1, 0],
    kind: "top",
    corners: [[0, 1, 1], [1, 1, 1], [1, 1, 0], [0, 1, 0]],
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]],
    shade: 1.04,
  },
  {
    dir: [0, -1, 0],
    kind: "bottom",
    corners: [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]],
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]],
    shade: 0.62,
  },
  {
    dir: [1, 0, 0],
    kind: "side",
    corners: [[1, 0, 1], [1, 0, 0], [1, 1, 0], [1, 1, 1]],
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]],
    shade: 0.87,
  },
  {
    dir: [-1, 0, 0],
    kind: "side",
    corners: [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]],
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]],
    shade: 0.81,
  },
  {
    dir: [0, 0, 1],
    kind: "side",
    corners: [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]],
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]],
    shade: 0.94,
  },
  {
    dir: [0, 0, -1],
    kind: "side",
    corners: [[1, 0, 0], [0, 0, 0], [0, 1, 0], [1, 1, 0]],
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]],
    shade: 0.89,
  },
];

const AO_CURVE = [1.0, 0.82, 0.64, 0.48] as const;

interface MeshAccumulator {
  positions: number[];
  normals: number[];
  uvs: number[];
  colors: number[];
  indices: number[];
}

function createAccumulator(): MeshAccumulator {
  return { positions: [], normals: [], uvs: [], colors: [], indices: [] };
}

function hashColorJitter(x: number, y: number, z: number): number {
  let h = Math.imul(x, 374761393) ^ Math.imul(y, 668265263) ^ Math.imul(z, 2147483647);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  const v = ((h ^ (h >>> 16)) & 0xff) / 255;
  return 0.95 + v * 0.1;
}

function buildGeometry(acc: MeshAccumulator): THREE.BufferGeometry {
  const geom = new THREE.BufferGeometry();
  geom.setAttribute("position", new THREE.Float32BufferAttribute(acc.positions, 3));
  geom.setAttribute("normal", new THREE.Float32BufferAttribute(acc.normals, 3));
  geom.setAttribute("uv", new THREE.Float32BufferAttribute(acc.uvs, 2));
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

export interface VoxelsHandle {
  readonly group: THREE.Group;
  dispose(): void;
}

export function buildSanctuaryVoxels(maxAnisotropy = 8): VoxelsHandle {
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

  const tileSpan = ATLAS_UV_CELL;
  const pad = ATLAS_UV_INSET;

  for (let i = 0; i < count; i += 1) {
    const x = xs[i] ?? 0;
    const y = ys[i] ?? 0;
    const z = zs[i] ?? 0;
    const matId = mats[i] ?? 4;
    const shp = shapes[i] ?? 0;
    const visual = BLOCK_VISUALS[matId] ?? BLOCK_VISUALS[4]!;
    const acc = buckets[visual.bucket];
    const jitter = visual.bucket === "opaque" ? hashColorJitter(x, y, z) : 1.0;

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
      sy = visual.bucket === "water" ? 0.85 : 0.14;
    }

    for (const face of FACES) {
      const [dx, dy, dz] = face.dir;
      if (shp === 0 && visual.bucket !== "water" && isSolid(x + dx, y + dy, z + dz) === 1) {
        continue;
      }

      const tileId = face.kind === "top" ? visual.top : face.kind === "bottom" ? visual.bottom : visual.side;
      const tx = tileId % ATLAS_GRID;
      const ty = Math.floor(tileId / ATLAS_GRID);
      const u0 = tx * tileSpan + pad;
      const u1 = (tx + 1) * tileSpan - pad;
      const vTop = 1 - ty * tileSpan - pad;
      const vBot = 1 - (ty + 1) * tileSpan + pad;

      const baseVertex = acc.positions.length / 3;
      const aoValues: number[] = [];

      for (let cIdx = 0; cIdx < face.corners.length; cIdx += 1) {
        const [cx, cy, cz] = face.corners[cIdx]!;
        const [lu, lv] = face.uvs[cIdx]!;
        acc.positions.push(x + ox + cx * sx, y + oy + cy * sy, z + oz + cz * sz);
        acc.normals.push(dx, dy, dz);
        acc.uvs.push(lu === 0 ? u0 : u1, lv === 0 ? vBot : vTop);

        let aoFactor = 1.0;
        if (visual.bucket === "opaque" && shp === 0) {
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
        const lum = Math.min(1, visual.bucket === "opaque" ? face.shade * jitter * aoFactor : face.shade);
        acc.colors.push(lum, lum, lum);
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

  const atlas = createMinecraftBlockAtlas(maxAnisotropy);
  const group = new THREE.Group();
  group.name = "SanctuaryVoxels";
  const disposables: Array<{ dispose: () => void }> = [atlas];

  const opaqueGeo = buildGeometry(buckets.opaque);
  const opaqueMat = new THREE.MeshStandardMaterial({
    map: atlas,
    vertexColors: true,
    roughness: 0.92,
    metalness: 0.02,
  });
  disposables.push(opaqueGeo, opaqueMat);
  group.add(new THREE.Mesh(opaqueGeo, opaqueMat));

  const warmGeo = buildGeometry(buckets.warm);
  const warmMat = new THREE.MeshBasicMaterial({
    map: atlas,
    vertexColors: true,
    toneMapped: false,
  });
  disposables.push(warmGeo, warmMat);
  group.add(new THREE.Mesh(warmGeo, warmMat));

  const crystalGeo = buildGeometry(buckets.crystal);
  const crystalMat = new THREE.MeshBasicMaterial({
    map: atlas,
    vertexColors: true,
    toneMapped: false,
  });
  disposables.push(crystalGeo, crystalMat);
  group.add(new THREE.Mesh(crystalGeo, crystalMat));

  if (buckets.water.positions.length > 0) {
    const waterGeo = buildGeometry(buckets.water);
    const waterMat = new THREE.MeshStandardMaterial({
      map: atlas,
      vertexColors: true,
      transparent: true,
      opacity: 0.8,
      roughness: 0.22,
      metalness: 0.1,
    });
    disposables.push(waterGeo, waterMat);
    group.add(new THREE.Mesh(waterGeo, waterMat));
  }

  return {
    group,
    dispose(): void {
      for (const item of disposables) {
        item.dispose();
      }
    },
  };
}
