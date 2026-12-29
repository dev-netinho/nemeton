import * as THREE from "three";
import { OrbitControls } from "three/examples/jsm/controls/OrbitControls.js";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";
import { TUTORIALS, type EditionId, type TutorialId } from "../data/nemeton";
import { createArmillaryRings, type ArmillaryHandle } from "./armillary";
import { createTutorialLandmarks3D, type TutorialLandmarks3DHandle } from "./landmarks3d";
import { createAtmosphere, type AtmosphereHandle } from "./shaders";
import { buildSanctuaryVoxels, type VoxelsHandle } from "./voxels";

export interface AnchorScreenCoords {
  readonly java: { x: number; y: number };
  readonly bedrock: { x: number; y: number };
  readonly horizon: { x: number; y: number };
}

export interface SanctuarySceneCallbacks {
  onAnchorsUpdate?: (anchors: AnchorScreenCoords) => void;
  onCameraDirtyChange?: (dirty: boolean) => void;
  onReady?: () => void;
  onError?: (message: string) => void;
}

const DEFAULT_CAMERA_POS = new THREE.Vector3(0, 94, 248);
const DEFAULT_TARGET = new THREE.Vector3(0, 30, 0);
const MIN_MANUAL_DISTANCE = 130;
const MAX_MANUAL_DISTANCE = 305;

export class SanctuaryScene {
  private readonly canvas: HTMLCanvasElement;
  private readonly callbacks: SanctuarySceneCallbacks;
  private readonly renderer: THREE.WebGLRenderer;
  private readonly scene: THREE.Scene;
  private readonly camera: THREE.PerspectiveCamera;
  private readonly controls: OrbitControls;
  private readonly armillary: ArmillaryHandle;
  private readonly landmarks3d: TutorialLandmarks3DHandle;
  private readonly atmosphere: AtmosphereHandle;
  private readonly voxels: VoxelsHandle;
  private readonly envTarget: THREE.WebGLRenderTarget;
  private readonly clock = new THREE.Clock();

  private readonly desiredCamPos = DEFAULT_CAMERA_POS.clone();
  private readonly desiredTarget = DEFAULT_TARGET.clone();
  private isTransitioning = false;
  private focusedTutorial: TutorialId | null = null;
  private userMovedCamera = false;
  private userDragging = false;
  private reducedMotion = false;
  private cursorX = 0;
  private cursorY = 0;
  private rafId = 0;
  private disposed = false;

  private readonly tempVec = new THREE.Vector3();
  private readonly anchorScratchA = new THREE.Vector3();
  private readonly anchorScratchB = new THREE.Vector3();
  private readonly anchorScratchC = new THREE.Vector3();
  private readonly offsetScratch = new THREE.Vector3();

  constructor(canvas: HTMLCanvasElement, callbacks: SanctuarySceneCallbacks = {}) {
    this.canvas = canvas;
    this.callbacks = callbacks;
    this.reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

    this.renderer = new THREE.WebGLRenderer({
      canvas,
      antialias: true,
      alpha: true,
      powerPreference: "high-performance",
      preserveDrawingBuffer: true,
    });
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
    this.renderer.toneMappingExposure = 1.12;
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;

    this.scene = new THREE.Scene();

    const pmrem = new THREE.PMREMGenerator(this.renderer);
    const roomEnv = new RoomEnvironment();
    this.envTarget = pmrem.fromScene(roomEnv, 0.04);
    roomEnv.dispose();
    pmrem.dispose();

    this.camera = new THREE.PerspectiveCamera(32, 16 / 9, 1, 800);
    this.camera.position.copy(DEFAULT_CAMERA_POS);

    this.controls = new OrbitControls(this.camera, canvas);
    this.controls.enableDamping = true;
    this.controls.dampingFactor = 0.06;
    this.controls.enablePan = false;
    this.controls.enableZoom = false;
    this.controls.minDistance = 16;
    this.controls.maxDistance = 320;
    this.controls.minPolarAngle = 0.25;
    this.controls.maxPolarAngle = Math.PI * 0.46;
    this.controls.target.copy(DEFAULT_TARGET);
    this.controls.autoRotate = false;

    this.controls.addEventListener("start", () => {
      this.userDragging = true;
      this.isTransitioning = false;
      this.setCameraDirty(true);
    });
    this.controls.addEventListener("end", () => {
      this.userDragging = false;
    });

    this.setupLights();

    this.armillary = createArmillaryRings(this.envTarget.texture);
    this.scene.add(this.armillary.group);

    this.landmarks3d = createTutorialLandmarks3D();
    this.scene.add(this.landmarks3d.group);

    this.atmosphere = createAtmosphere();
    this.scene.add(this.atmosphere.group);

    const maxAnisotropy = this.renderer.capabilities.getMaxAnisotropy();
    this.voxels = buildSanctuaryVoxels(maxAnisotropy);
    this.scene.add(this.voxels.group);

    this.resize();
    window.addEventListener("resize", this.handleResize);
    window.addEventListener("pointermove", this.handlePointerMove, { passive: true });

    this.renderer.render(this.scene, this.camera);
    this.callbacks.onReady?.();
    this.animate();
  }

  private setCameraDirty(dirty: boolean): void {
    if (this.userMovedCamera !== dirty) {
      this.userMovedCamera = dirty;
      this.callbacks.onCameraDirtyChange?.(dirty);
    }
  }

  private setupLights(): void {
    const hemi = new THREE.HemisphereLight(0xcbe8db, 0x16211c, 1.38);
    this.scene.add(hemi);

    const moonKey = new THREE.DirectionalLight(0xf6fff9, 1.82);
    moonKey.position.set(64, 118, 86);
    this.scene.add(moonKey);

    const torchFill = new THREE.DirectionalLight(0xffdca3, 1.25);
    torchFill.position.set(-76, 62, 92);
    this.scene.add(torchFill);

    const rimLight = new THREE.DirectionalLight(0x88e6d2, 0.78);
    rimLight.position.set(-60, 52, -75);
    this.scene.add(rimLight);

    const heartLight = new THREE.PointLight(0xa864ff, 440, 74, 1.55);
    heartLight.position.set(0.5, 17.8, 5.2);
    this.scene.add(heartLight);

    const cyanPool = new THREE.PointLight(0x52e5ff, 125, 36, 1.7);
    cyanPool.position.set(0.5, 4.5, 5.5);
    this.scene.add(cyanPool);

    const warmLanterns: ReadonlyArray<readonly [number, number, number]> = [
      [-14, 7.5, 19],
      [14, 7.5, 19],
      [-22, 7.5, 6],
      [22, 7.5, 6],
      [16, 7.5, -16],
      [-16, 7.5, -16],
    ];
    for (const [lx, ly, lz] of warmLanterns) {
      const warm = new THREE.PointLight(0xffb44c, 220, 40, 1.55);
      warm.position.set(lx, ly, lz);
      this.scene.add(warm);
    }
  }

  public zoomBy(scaleFactor: number): void {
    if (this.focusedTutorial !== null) {
      return;
    }
    this.offsetScratch.copy(this.camera.position).sub(this.controls.target);
    const currentDist = this.offsetScratch.length();
    const nextDist = THREE.MathUtils.clamp(
      currentDist * scaleFactor,
      MIN_MANUAL_DISTANCE,
      MAX_MANUAL_DISTANCE,
    );
    this.offsetScratch.setLength(nextDist);
    this.desiredCamPos.copy(this.controls.target).add(this.offsetScratch);
    this.desiredTarget.copy(this.controls.target);
    this.isTransitioning = true;
    this.setCameraDirty(true);
  }

  public focusTutorial(id: TutorialId | null): void {
    this.focusedTutorial = id;
    this.landmarks3d.setFocused(id);
    this.armillary.setPartedForFocus(id !== null);

    if (id === null) {
      this.desiredCamPos.copy(DEFAULT_CAMERA_POS);
      this.desiredTarget.copy(DEFAULT_TARGET);
      this.isTransitioning = true;
      this.setCameraDirty(false);
      return;
    }

    const spec = TUTORIALS.find((t) => t.id === id);
    if (!spec) {
      return;
    }
    this.desiredCamPos.set(spec.focusCamera[0], spec.focusCamera[1], spec.focusCamera[2]);
    this.desiredTarget.set(spec.focusTarget[0], spec.focusTarget[1], spec.focusTarget[2]);
    this.isTransitioning = true;
    this.setCameraDirty(true);
  }

  public highlightEdition(id: EditionId | null): void {
    this.armillary.setHighlightedEdition(id);
  }

  public resetView(): void {
    this.focusTutorial(null);
  }

  private readonly handleResize = (): void => {
    this.resize();
  };

  private readonly handlePointerMove = (event: PointerEvent): void => {
    this.cursorX = (event.clientX / Math.max(1, window.innerWidth)) * 2 - 1;
    this.cursorY = (event.clientY / Math.max(1, window.innerHeight)) * 2 - 1;
    this.armillary.setCursorInfluence(this.cursorX, this.cursorY);
  };

  public resize(): void {
    const parent = this.canvas.parentElement;
    const width = Math.max(1, parent?.clientWidth ?? window.innerWidth);
    const height = Math.max(1, parent?.clientHeight ?? window.innerHeight);
    this.renderer.setSize(width, height, false);
    this.camera.aspect = width / height;
    this.camera.updateProjectionMatrix();
  }

  private projectToViewport(worldPoint: THREE.Vector3): { x: number; y: number } {
    this.tempVec.copy(worldPoint).project(this.camera);
    const w = this.canvas.clientWidth || 1344;
    const h = this.canvas.clientHeight || 756;
    return {
      x: (this.tempVec.x * 0.5 + 0.5) * w,
      y: (-this.tempVec.y * 0.5 + 0.5) * h,
    };
  }

  private readonly animate = (): void => {
    if (this.disposed) {
      return;
    }
    this.rafId = window.requestAnimationFrame(this.animate);

    const dt = Math.min(this.clock.getDelta(), 0.05);
    const elapsed = this.clock.elapsedTime;

    if (this.isTransitioning && !this.userDragging) {
      const lerpAlpha = 1 - Math.exp(-dt * 4.8);
      this.camera.position.lerp(this.desiredCamPos, lerpAlpha);
      this.controls.target.lerp(this.desiredTarget, lerpAlpha);
      if (
        this.camera.position.distanceTo(this.desiredCamPos) < 0.25 &&
        this.controls.target.distanceTo(this.desiredTarget) < 0.15
      ) {
        this.isTransitioning = false;
      }
    } else if (!this.userMovedCamera && !this.userDragging && !this.reducedMotion && this.focusedTutorial === null) {
      const swayAngle = Math.sin(elapsed * 0.26) * 0.12;
      const radius = DEFAULT_CAMERA_POS.z;
      this.camera.position.x = Math.sin(swayAngle) * radius;
      this.camera.position.z = Math.cos(swayAngle) * radius;
      this.camera.position.y = DEFAULT_CAMERA_POS.y;
    }

    this.controls.update();
    this.armillary.update(dt, elapsed);
    this.landmarks3d.update(elapsed);
    this.atmosphere.update(elapsed, this.cursorX, this.cursorY);

    this.renderer.render(this.scene, this.camera);

    if (this.callbacks.onAnchorsUpdate && this.focusedTutorial === null) {
      const javaW = this.armillary.getAnchorWorld("java", this.camera, this.anchorScratchA);
      const bedrockW = this.armillary.getAnchorWorld("bedrock", this.camera, this.anchorScratchB);
      const horizonW = this.armillary.getAnchorWorld("horizon", this.camera, this.anchorScratchC);
      this.callbacks.onAnchorsUpdate({
        java: this.projectToViewport(javaW),
        bedrock: this.projectToViewport(bedrockW),
        horizon: this.projectToViewport(horizonW),
      });
    }
  };

  public dispose(): void {
    this.disposed = true;
    window.cancelAnimationFrame(this.rafId);
    window.removeEventListener("resize", this.handleResize);
    window.removeEventListener("pointermove", this.handlePointerMove);
    this.controls.dispose();
    this.armillary.dispose();
    this.landmarks3d.dispose();
    this.atmosphere.dispose();
    this.voxels.dispose();
    this.envTarget.dispose();
    this.renderer.dispose();
  }
}
