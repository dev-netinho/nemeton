import * as THREE from "three";

export const ATLAS_GRID = 8;
const CORE_PIXELS = 16;
const PIXEL_SCALE = 2;
const CORE_SIZE = CORE_PIXELS * PIXEL_SCALE;
const GUTTER = 16;
const CELL_SIZE = CORE_SIZE + GUTTER * 2;
const ATLAS_SIZE = ATLAS_GRID * CELL_SIZE;

export const ATLAS_UV_CELL = 1 / ATLAS_GRID;
export const ATLAS_UV_INSET = (GUTTER + 0.35) / ATLAS_SIZE;

export const TILE = {
  GRASS_TOP: 0,
  GRASS_SIDE: 1,
  DIRT: 2,
  MOSS: 3,
  STONE: 4,
  STONE_BRICKS: 5,
  MOSSY_BRICKS: 6,
  DEEPSLATE: 7,
  DARK_OAK_BARK: 8,
  DARK_OAK_TOP: 9,
  SPRUCE_PLANKS: 10,
  OAK_LEAVES: 11,
  DARK_OAK_LEAVES: 12,
  AZALEA_LEAVES: 13,
  FLOWERING_LEAVES: 14,
  SPRUCE_LEAVES: 15,
  PLASTER: 16,
  ROOF_SLATE: 17,
  ROOF_TIMBER: 18,
  CRYSTAL_AMETHYST: 19,
  CRYSTAL_CYAN: 20,
  WARM_LANTERN: 21,
  WARM_WINDOW: 22,
  ARCANE_WINDOW: 23,
  WATER: 24,
  WOOL_GREEN: 25,
  WOOL_GOLD: 26,
  WOOL_RED: 27,
  WOOL_AQUA: 28,
  WOOL_PURPLE: 29,
  FLORA: 30,
  IRON: 31,
  SOUL_LANTERN: 32,
} as const;

export type TileIndex = (typeof TILE)[keyof typeof TILE];

function makeRng(seedStart: number): () => number {
  let state = seedStart >>> 0;
  return () => {
    state = (Math.imul(state, 1664525) + 1013904223) >>> 0;
    return state / 4294967296;
  };
}

function drawTile(
  ctx: CanvasRenderingContext2D,
  tileIndex: number,
  paint: (px: (x: number, y: number, color: string) => void, rand: () => number) => void,
): void {
  const cellX = (tileIndex % ATLAS_GRID) * CELL_SIZE;
  const cellY = Math.floor(tileIndex / ATLAS_GRID) * CELL_SIZE;
  const pixels: string[] = new Array<string>(CORE_PIXELS * CORE_PIXELS).fill("#808080");
  const rand = makeRng(1337 + tileIndex * 7919);

  const px = (x: number, y: number, color: string): void => {
    if (x < 0 || x >= CORE_PIXELS || y < 0 || y >= CORE_PIXELS) {
      return;
    }
    pixels[y * CORE_PIXELS + x] = color;
  };
  paint(px, rand);

  const colorAt = (x: number, y: number): string => {
    const cx = Math.max(0, Math.min(CORE_PIXELS - 1, x));
    const cy = Math.max(0, Math.min(CORE_PIXELS - 1, y));
    return pixels[cy * CORE_PIXELS + cx] ?? "#808080";
  };

  for (let y = 0; y < CORE_PIXELS; y += 1) {
    for (let x = 0; x < CORE_PIXELS; x += 1) {
      ctx.fillStyle = colorAt(x, y);
      ctx.fillRect(
        cellX + GUTTER + x * PIXEL_SCALE,
        cellY + GUTTER + y * PIXEL_SCALE,
        PIXEL_SCALE,
        PIXEL_SCALE,
      );
    }
  }

  for (let x = 0; x < CORE_PIXELS; x += 1) {
    const gx = cellX + GUTTER + x * PIXEL_SCALE;
    ctx.fillStyle = colorAt(x, 0);
    ctx.fillRect(gx, cellY, PIXEL_SCALE, GUTTER);
    ctx.fillStyle = colorAt(x, CORE_PIXELS - 1);
    ctx.fillRect(gx, cellY + GUTTER + CORE_SIZE, PIXEL_SCALE, GUTTER);
  }

  for (let y = 0; y < CORE_PIXELS; y += 1) {
    const gy = cellY + GUTTER + y * PIXEL_SCALE;
    ctx.fillStyle = colorAt(0, y);
    ctx.fillRect(cellX, gy, GUTTER, PIXEL_SCALE);
    ctx.fillStyle = colorAt(CORE_PIXELS - 1, y);
    ctx.fillRect(cellX + GUTTER + CORE_SIZE, gy, GUTTER, PIXEL_SCALE);
  }

  ctx.fillStyle = colorAt(0, 0);
  ctx.fillRect(cellX, cellY, GUTTER, GUTTER);
  ctx.fillStyle = colorAt(CORE_PIXELS - 1, 0);
  ctx.fillRect(cellX + GUTTER + CORE_SIZE, cellY, GUTTER, GUTTER);
  ctx.fillStyle = colorAt(0, CORE_PIXELS - 1);
  ctx.fillRect(cellX, cellY + GUTTER + CORE_SIZE, GUTTER, GUTTER);
  ctx.fillStyle = colorAt(CORE_PIXELS - 1, CORE_PIXELS - 1);
  ctx.fillRect(cellX + GUTTER + CORE_SIZE, cellY + GUTTER + CORE_SIZE, GUTTER, GUTTER);
}

function pick<T>(arr: readonly T[], r: number): T {
  return arr[Math.min(arr.length - 1, Math.floor(r * arr.length))]!;
}

function fillNoise(
  px: (x: number, y: number, color: string) => void,
  rand: () => number,
  colors: readonly string[],
): void {
  for (let y = 0; y < 16; y += 1) {
    for (let x = 0; x < 16; x += 1) {
      px(x, y, pick(colors, rand()));
    }
  }
}

export function createMinecraftBlockAtlas(maxAnisotropy = 8): THREE.CanvasTexture {
  const canvas = document.createElement("canvas");
  canvas.width = ATLAS_SIZE;
  canvas.height = ATLAS_SIZE;
  const ctx = canvas.getContext("2d");

  if (ctx) {
    ctx.imageSmoothingEnabled = false;
    ctx.fillStyle = "#808080";
    ctx.fillRect(0, 0, ATLAS_SIZE, ATLAS_SIZE);

    drawTile(ctx, TILE.GRASS_TOP, (px, rand) => {
      fillNoise(px, rand, ["#559b41", "#4b8c38", "#61aa4a", "#437f32", "#6bb653"]);
    });

    drawTile(ctx, TILE.GRASS_SIDE, (px, rand) => {
      const dirtColors = ["#7c5839", "#69482d", "#8d6644", "#5c3f26"];
      const grassColors = ["#57a042", "#4c8f39", "#65b04d", "#417e31"];
      const overhang = [4, 5, 4, 3, 5, 6, 4, 3, 5, 4, 6, 5, 3, 4, 5, 4];
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const depth = overhang[x] ?? 4;
          if (y < depth) {
            px(x, y, y === depth - 1 ? "#3c722c" : pick(grassColors, rand()));
          } else if (rand() < 0.08) {
            px(x, y, "#8a8e92");
          } else {
            px(x, y, pick(dirtColors, rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.DIRT, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          if (rand() < 0.08) {
            px(x, y, "#878c90");
          } else {
            px(x, y, pick(["#7b5738", "#69482d", "#8c6543", "#5b3e26"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.MOSS, (px, rand) => {
      fillNoise(px, rand, ["#518b3c", "#62a047", "#437730", "#6fb052", "#3a6929"]);
    });

    drawTile(ctx, TILE.STONE, (px, rand) => {
      const tones = ["#7d838a", "#72787f", "#8a9097", "#676d74"];
      for (let y = 0; y < 16; y += 1) {
        const streak = rand() < 0.45 ? 1 : 0;
        for (let x = 0; x < 16; x += 1) {
          const idx = Math.min(3, Math.floor(rand() * 3.2) + ((x + y) % 4 === 0 ? streak : 0));
          px(x, y, tones[idx] ?? "#7d838a");
        }
      }
    });

    const drawBricks = (
      px: (x: number, y: number, color: string) => void,
      rand: () => number,
      base: readonly string[],
      mortar: string,
      highlight: string,
      mossy: boolean,
    ): void => {
      for (let y = 0; y < 16; y += 1) {
        const row = y < 8 ? 0 : 1;
        const localY = y % 8;
        for (let x = 0; x < 16; x += 1) {
          const shiftX = row === 0 ? x : (x + 8) % 16;
          const isMortar = localY === 7 || shiftX === 0;
          if (isMortar) {
            px(x, y, mossy && rand() < 0.55 ? "#4a8436" : mortar);
          } else if (localY === 0 || shiftX === 1) {
            px(x, y, mossy && rand() < 0.2 ? "#599842" : highlight);
          } else if (mossy && rand() < 0.22) {
            px(x, y, pick(["#4c8638", "#5da045", "#3f702d"], rand()));
          } else {
            px(x, y, pick(base, rand()));
          }
        }
      }
    };

    drawTile(ctx, TILE.STONE_BRICKS, (px, rand) => {
      drawBricks(px, rand, ["#828992", "#767d86", "#8d949d", "#6d747d"], "#4c525a", "#9aa1aa", false);
    });

    drawTile(ctx, TILE.MOSSY_BRICKS, (px, rand) => {
      drawBricks(px, rand, ["#7d858a", "#6f777d", "#878f94"], "#455249", "#929a9e", true);
    });

    drawTile(ctx, TILE.DEEPSLATE, (px, rand) => {
      drawBricks(px, rand, ["#464d56", "#3d434c", "#4f5762", "#353b43"], "#23272d", "#5b6470", false);
    });

    drawTile(ctx, TILE.DARK_OAK_BARK, (px, rand) => {
      const bark = ["#4e3523", "#3e2819", "#5c402b", "#312014"];
      for (let x = 0; x < 16; x += 1) {
        const colTone = x % 4 === 0 ? 1 : x % 4 === 2 ? 2 : 0;
        for (let y = 0; y < 16; y += 1) {
          const jitter = rand() < 0.25 ? 3 : colTone;
          px(x, y, bark[jitter] ?? "#4e3523");
        }
      }
    });

    drawTile(ctx, TILE.DARK_OAK_TOP, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
          if (d >= 6.5) {
            px(x, y, rand() < 0.5 ? "#3c2718" : "#4b3220");
          } else if (Math.floor(d) % 2 === 0) {
            px(x, y, "#6c4b32");
          } else {
            px(x, y, "#815c3f");
          }
        }
      }
    });

    drawTile(ctx, TILE.SPRUCE_PLANKS, (px, rand) => {
      const tones = ["#7a5536", "#6d4b2f", "#88603e", "#634329"];
      for (let y = 0; y < 16; y += 1) {
        const plankY = y % 4;
        const seamX = Math.floor(y / 4) % 2 === 0 ? 11 : 4;
        for (let x = 0; x < 16; x += 1) {
          if (plankY === 3 || x === seamX) {
            px(x, y, "#4a321e");
          } else if (plankY === 0) {
            px(x, y, "#916946");
          } else {
            px(x, y, pick(tones, rand()));
          }
        }
      }
    });

    const drawLeaves = (
      px: (x: number, y: number, color: string) => void,
      rand: () => number,
      greens: readonly string[],
      shadow: string,
      blossoms?: readonly string[],
    ): void => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const checker = (x + y * 3) % 5 === 0 && rand() < 0.55;
          if (checker) {
            px(x, y, shadow);
          } else if (blossoms && rand() < 0.13) {
            px(x, y, pick(blossoms, rand()));
          } else {
            px(x, y, pick(greens, rand()));
          }
        }
      }
    };

    drawTile(ctx, TILE.OAK_LEAVES, (px, rand) => {
      drawLeaves(px, rand, ["#46893b", "#57a047", "#3b7731", "#64b052"], "#254e20");
    });

    drawTile(ctx, TILE.DARK_OAK_LEAVES, (px, rand) => {
      drawLeaves(px, rand, ["#356f30", "#42833a", "#2b5c27"], "#1a3c19");
    });

    drawTile(ctx, TILE.AZALEA_LEAVES, (px, rand) => {
      drawLeaves(px, rand, ["#5aa244", "#6db852", "#4b8c38", "#79c45c"], "#2d5c24");
    });

    drawTile(ctx, TILE.FLOWERING_LEAVES, (px, rand) => {
      drawLeaves(
        px,
        rand,
        ["#579b43", "#498737", "#67ad50"],
        "#2b5623",
        ["#cf82f5", "#e7b2ff", "#b562df"],
      );
    });

    drawTile(ctx, TILE.SPRUCE_LEAVES, (px, rand) => {
      drawLeaves(px, rand, ["#33684a", "#3f7a58", "#29573d"], "#1b3c2a");
    });

    drawTile(ctx, TILE.PLASTER, (px, rand) => {
      fillNoise(px, rand, ["#e4d9c4", "#d9ccb4", "#ede4d3", "#cec0a6"]);
    });

    drawTile(ctx, TILE.ROOF_SLATE, (px, rand) => {
      drawBricks(px, rand, ["#3a4250", "#303743", "#444e5e"], "#20252e", "#525d70", false);
    });

    drawTile(ctx, TILE.ROOF_TIMBER, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        const row = y % 4;
        for (let x = 0; x < 16; x += 1) {
          if (row === 3) {
            px(x, y, "#3b2515");
          } else if (row === 0) {
            px(x, y, "#7b5333");
          } else {
            px(x, y, pick(["#644127", "#573720", "#714b2d"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.CRYSTAL_AMETHYST, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const diag = (x + y) % 6;
          if (diag === 0 || diag === 1) {
            px(x, y, "#e2beff");
          } else if (x === 0 || y === 0 || x === 15 || y === 15) {
            px(x, y, "#7b3cd4");
          } else {
            px(x, y, pick(["#b16eff", "#9e54f2", "#c890ff"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.CRYSTAL_CYAN, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const border = x <= 1 || x >= 14 || y <= 1 || y >= 14;
          const core = x >= 4 && x <= 11 && y >= 4 && y <= 11;
          if (border) {
            px(x, y, "#3b9fb6");
          } else if (core) {
            px(x, y, pick(["#c9fdff", "#8ef4ff", "#e8ffff"], rand()));
          } else {
            px(x, y, pick(["#5ce4f7", "#76ecfc"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.WARM_LANTERN, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const ironFrame = y <= 2 || y >= 13 || x <= 2 || x >= 13 || x === 7 || x === 8;
          if (ironFrame && (y <= 2 || y >= 13 || x <= 2 || x >= 13)) {
            px(x, y, pick(["#363b42", "#474e57", "#272b30"], rand()));
          } else if (y >= 5 && y <= 10 && x >= 5 && x <= 10) {
            px(x, y, pick(["#fff3b0", "#ffe078", "#ffcb52"], rand()));
          } else {
            px(x, y, pick(["#ffbe45", "#f29d2c", "#ffd56b"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.WARM_WINDOW, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const frame = x === 0 || x === 15 || y === 0 || y === 15 || x === 7 || x === 8 || y === 7 || y === 8;
          if (frame) {
            px(x, y, "#4a321e");
          } else {
            px(x, y, pick(["#ffde7d", "#ffca54", "#ffe99e", "#f7b33e"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.ARCANE_WINDOW, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const frame = x === 0 || x === 15 || y === 0 || y === 15 || x === 7 || y === 7;
          if (frame) {
            px(x, y, "#342648");
          } else {
            px(x, y, pick(["#c98cff", "#b26ef7", "#e0b5ff"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.WATER, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const wave = (x + y * 2) % 7 === 0;
          px(x, y, wave ? "#5bb3e8" : pick(["#2f83bd", "#3a91cc", "#2974aa"], rand()));
        }
      }
    });

    const drawWool = (
      px: (x: number, y: number, color: string) => void,
      rand: () => number,
      colors: readonly string[],
    ): void => {
      fillNoise(px, rand, colors);
    };

    drawTile(ctx, TILE.WOOL_GREEN, (px, rand) => drawWool(px, rand, ["#46c462", "#3ab255", "#58d473"]));
    drawTile(ctx, TILE.WOOL_GOLD, (px, rand) => drawWool(px, rand, ["#f0c451", "#dfae3c", "#f9d673"]));
    drawTile(ctx, TILE.WOOL_RED, (px, rand) => drawWool(px, rand, ["#d44e48", "#be3e38", "#e2635d"]));
    drawTile(ctx, TILE.WOOL_AQUA, (px, rand) => drawWool(px, rand, ["#4ed3ee", "#38bedc", "#74e2f7"]));
    drawTile(ctx, TILE.WOOL_PURPLE, (px, rand) => drawWool(px, rand, ["#9e62ea", "#894cd6", "#b680f5"]));

    drawTile(ctx, TILE.FLORA, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          if (y < 7) {
            px(x, y, pick(["#f4a24c", "#ffcf5c", "#e85d52", "#f57c68"], rand()));
          } else {
            px(x, y, pick(["#458838", "#559e44", "#35702a"], rand()));
          }
        }
      }
    });

    drawTile(ctx, TILE.IRON, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const edge = x === 0 || x === 15 || y === 0 || y === 15;
          px(x, y, edge ? "#5d6878" : pick(["#9ca8ba", "#8793a6", "#b6c2d4"], rand()));
        }
      }
    });

    drawTile(ctx, TILE.SOUL_LANTERN, (px, rand) => {
      for (let y = 0; y < 16; y += 1) {
        for (let x = 0; x < 16; x += 1) {
          const ironFrame = y <= 2 || y >= 13 || x <= 2 || x >= 13;
          if (ironFrame) {
            px(x, y, pick(["#333940", "#454d56"], rand()));
          } else if (y >= 5 && y <= 10 && x >= 5 && x <= 10) {
            px(x, y, pick(["#c9feff", "#88f4ff"], rand()));
          } else {
            px(x, y, pick(["#46d8f2", "#2fb8d4"], rand()));
          }
        }
      }
    });
  }

  const texture = new THREE.CanvasTexture(canvas);
  texture.magFilter = THREE.NearestFilter;
  texture.minFilter = THREE.LinearMipmapLinearFilter;
  texture.generateMipmaps = true;
  texture.anisotropy = Math.max(1, Math.min(16, maxAnisotropy));
  texture.colorSpace = THREE.SRGBColorSpace;
  texture.needsUpdate = true;
  return texture;
}
