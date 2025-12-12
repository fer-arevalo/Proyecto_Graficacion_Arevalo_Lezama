package MainChess;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLEventListener;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.util.FPSAnimator;
import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.util.gl2.GLUT;
import com.jogamp.opengl.util.texture.Texture;
import com.jogamp.opengl.util.texture.TextureIO;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class MainChess extends GLJPanel implements GLEventListener, KeyListener,
        MouseListener, MouseMotionListener {

    private static final int WIDTH = 800;
    private static final int HEIGHT = 600;
    private static final int FPS = 60;

    private GLU glu;
    private GLUT glut;

    private Texture maderaTexture;
    private Texture tableroTexture;

    // cámara centrada en el tablero (center spawn)
    private float camX = 4.0f, camY = 1.2f, camZ = 4.0f; // START in center of board
    // direction vector will be computed from yaw/pitch
    private float dirX = 0, dirY = 0, dirZ = -1;

    // orientation
    private float yaw = 0f;    // degrees, 0 -> looking -Z
    private float pitch = -10f; // slight downward look

    // mouse dragging state
    private int lastMouseX = 0;
    private int lastMouseY = 0;
    private boolean dragging = false;
    private final float MOUSE_SENS = 0.2f; // adjust sensitivity

    // collision: store piece centers (x,z) and radii
    private final List<float[]> piecePositions = new ArrayList<>(); // each: {x, y, z, radius}
    
    // NUEVO: Para animación de piezas
    private final List<float[]> pieceOriginalPositions = new ArrayList<>(); // Posiciones originales
    private final List<float[]> pieceTargetPositions = new ArrayList<>(); // Posiciones objetivo
    private final List<Long> pieceMovementStartTimes = new ArrayList<>(); // Tiempos de inicio de movimiento
    private boolean piecesMoving = false;
    private long lastMoveTime = 0;
    private final long MOVE_INTERVAL = 8000; // 8 segundos entre movimientos
    private final long MOVE_DURATION = 4000; // 4 segundos para completar el movimiento

    // ADDED: shadow & reflection helpers
    private final float[] lightPos = {10f, 12f, 10f, 1f}; // world-space light position used for shadows/reflection
    
    // NUEVO: Para reflejo del tablero
    private boolean reflectionEnabled = true;
    
    public MainChess() {
        this.addGLEventListener(this);
        this.addKeyListener(this);
        this.addMouseListener(this);
        this.addMouseMotionListener(this);
        this.setFocusable(true);
        this.requestFocusInWindow();
    }

    @Override
    public void init(GLAutoDrawable drawable) {
        GL2 gl = drawable.getGL().getGL2();

        // estado GL básico
        gl.glEnable(GL2.GL_DEPTH_TEST);
        gl.glEnable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_LIGHT0);
        gl.glEnable(GL2.GL_COLOR_MATERIAL);
        gl.glColorMaterial(GL2.GL_FRONT, GL2.GL_AMBIENT_AND_DIFFUSE);

        // luz agradable (también usada como fuente para la sombra proyectada)
        float[] lightDiff = {0.6f, 0.6f, 0.6f, 1f}; // Aumentado para mejor iluminación
        float[] lightAmb = {0.4f, 0.4f, 0.4f, 1f}; // Reducido para sombras más suaves
        float[] lightSpec = {1.0f, 1.0f, 1.0f, 1f}; // Añadido componente especular
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_POSITION, lightPos, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_DIFFUSE, lightDiff, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_AMBIENT, lightAmb, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_SPECULAR, lightSpec, 0);
        
        // Añadir una segunda luz para mejor iluminación
        gl.glEnable(GL2.GL_LIGHT1);
        float[] lightPos2 = {-5f, 8f, -5f, 1f};
        float[] lightDiff2 = {0.3f, 0.3f, 0.3f, 1f};
        float[] lightAmb2 = {0.2f, 0.2f, 0.2f, 1f};
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_POSITION, lightPos2, 0);
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_DIFFUSE, lightDiff2, 0);
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_AMBIENT, lightAmb2, 0);

        // material brillante suave para tablero (hacer que refleje)
        float[] spec = {0.8f, 0.8f, 0.8f, 1f}; // Reducido para reflejo más sutil
        gl.glMaterialfv(GL2.GL_FRONT, GL2.GL_SPECULAR, spec, 0);
        gl.glMaterialf(GL2.GL_FRONT, GL2.GL_SHININESS, 50f); // Reducido para reflejo más difuso

        glu = new GLU();
        glut = new GLUT();

        // CARGAR TEXTURA (desde carpeta "textures" en la raiz del proyecto)
        try {
            File f = new File("C:/Users/Kabrito/Documents/NetBeansProjects/Proyecto3D/src/MainChess/textures/marbel.jpg");
            maderaTexture = TextureIO.newTexture(f, true);
            // ajustes de filtrado/wrap
            maderaTexture.setTexParameteri(gl, GL2.GL_TEXTURE_MIN_FILTER, GL2.GL_LINEAR_MIPMAP_LINEAR);
            maderaTexture.setTexParameteri(gl, GL2.GL_TEXTURE_MAG_FILTER, GL2.GL_LINEAR);
            maderaTexture.setTexParameteri(gl, GL2.GL_TEXTURE_WRAP_S, GL2.GL_REPEAT);
            maderaTexture.setTexParameteri(gl, GL2.GL_TEXTURE_WRAP_T, GL2.GL_REPEAT);
        } catch (IOException ex) {
            System.out.println("Error cargando textura madera.jpg: " + ex.getMessage());
            maderaTexture = null;
        }
        // CARGAR TEXTURA DEL TABLERO (imagen 8x8)
        try {
            File f2 = new File("C:/Users/Kabrito/Documents/NetBeansProjects/Proyecto3D/src/MainChess/textures/tablero.jpg");
            tableroTexture = TextureIO.newTexture(f2, true);
            tableroTexture.setTexParameteri(gl, GL2.GL_TEXTURE_MIN_FILTER, GL2.GL_LINEAR_MIPMAP_LINEAR);
            tableroTexture.setTexParameteri(gl, GL2.GL_TEXTURE_MAG_FILTER, GL2.GL_LINEAR);
            tableroTexture.setTexParameteri(gl, GL2.GL_TEXTURE_WRAP_S, GL2.GL_REPEAT);
            tableroTexture.setTexParameteri(gl, GL2.GL_TEXTURE_WRAP_T, GL2.GL_REPEAT);
        } catch (IOException ex) {
            System.out.println("Error cargando textura tablero.jpg: " + ex.getMessage());
            tableroTexture = null;
        }

        // Prepare piecePositions for collision detection (approximate)
        buildPiecePositions();
        initPieceAnimations();
    }

    private void buildPiecePositions() {
        piecePositions.clear();
        pieceOriginalPositions.clear();
        
        // Row 0: big pieces at z=0.5
        for (int x = 0; x < 8; x++) {
            piecePositions.add(new float[]{x + 0.5f, 0.5f, 0.5f, 0.45f}); // radius ~0.45
            pieceOriginalPositions.add(new float[]{x + 0.5f, 0.5f, 0.5f});
        }
        // Row 1: pawns at z=1.5
        for (int x = 0; x < 8; x++) {
            piecePositions.add(new float[]{x + 0.5f, 0.3f, 1.5f, 0.35f});
            pieceOriginalPositions.add(new float[]{x + 0.5f, 0.3f, 1.5f});
        }
        // Row 6: pawns opposite
        for (int x = 0; x < 8; x++) {
            piecePositions.add(new float[]{x + 0.5f, 0.3f, 6.5f, 0.35f});
            pieceOriginalPositions.add(new float[]{x + 0.5f, 0.3f, 6.5f});
        }
        // Row 7: big pieces
        for (int x = 0; x < 8; x++) {
            piecePositions.add(new float[]{x + 0.5f, 0.6f, 7.5f, 0.45f});
            pieceOriginalPositions.add(new float[]{x + 0.5f, 0.6f, 7.5f});
        }
        
        // Inicializar listas de animación
        for (int i = 0; i < pieceOriginalPositions.size(); i++) {
            pieceTargetPositions.add(new float[]{
                pieceOriginalPositions.get(i)[0],
                pieceOriginalPositions.get(i)[1],
                pieceOriginalPositions.get(i)[2]
            });
            pieceMovementStartTimes.add(0L);
        }
    }
    
    private void initPieceAnimations() {
        lastMoveTime = System.currentTimeMillis();
        piecesMoving = false;
    }
    
    private void updatePieceAnimations() {
        long currentTime = System.currentTimeMillis();
        
        // Iniciar nuevo movimiento después del intervalo
        if (!piecesMoving && (currentTime - lastMoveTime > MOVE_INTERVAL)) {
            startNewMovement();
            piecesMoving = true;
            lastMoveTime = currentTime;
        }
        
        // Actualizar posiciones si estamos en movimiento
        if (piecesMoving) {
            boolean allDone = true;
            
            for (int i = 0; i < pieceOriginalPositions.size(); i++) {
                long startTime = pieceMovementStartTimes.get(i);
                float progress = (float)(currentTime - startTime) / MOVE_DURATION;
                
                if (progress < 1.0f) {
                    allDone = false;
                    // Movimiento de ida (0-0.5) o vuelta (0.5-1)
                    if (progress < 0.5f) {
                        // Ida: original -> target
                        float t = progress * 2.0f;
                        piecePositions.get(i)[0] = lerp(pieceOriginalPositions.get(i)[0], 
                                                       pieceTargetPositions.get(i)[0], t);
                        piecePositions.get(i)[2] = lerp(pieceOriginalPositions.get(i)[2], 
                                                       pieceTargetPositions.get(i)[2], t);
                    } else {
                        // Vuelta: target -> original
                        float t = (progress - 0.5f) * 2.0f;
                        piecePositions.get(i)[0] = lerp(pieceTargetPositions.get(i)[0], 
                                                       pieceOriginalPositions.get(i)[0], t);
                        piecePositions.get(i)[2] = lerp(pieceTargetPositions.get(i)[2], 
                                                       pieceOriginalPositions.get(i)[2], t);
                    }
                } else {
                    // Asegurar que está en posición original
                    piecePositions.get(i)[0] = pieceOriginalPositions.get(i)[0];
                    piecePositions.get(i)[2] = pieceOriginalPositions.get(i)[2];
                }
            }
            
            if (allDone) {
                piecesMoving = false;
            }
            
            repaint();
        }
    }
    
    private void startNewMovement() {
        long currentTime = System.currentTimeMillis();
        
        // Mover solo algunas piezas (por ejemplo, 4 piezas aleatorias)
        int piecesToMove = 4;
        for (int i = 0; i < piecesToMove; i++) {
            int pieceIndex = (int)(Math.random() * pieceOriginalPositions.size());
            
            // Determinar movimiento simple de ajedrez
            float[] original = pieceOriginalPositions.get(pieceIndex);
            float[] target = new float[3];
            
            // Movimientos básicos de ajedrez
            if (pieceIndex < 8) { // Piezas de la fila 0
                // Mover adelante 1 o 2 casillas
                target[0] = original[0];
                target[1] = original[1];
                target[2] = original[2] + 1 + (int)(Math.random() * 2);
            } else if (pieceIndex < 16) { // Peones fila 1
                // Peones mueven adelante
                target[0] = original[0];
                target[1] = original[1];
                target[2] = original[2] + 1;
            } else if (pieceIndex < 24) { // Peones fila 6
                // Peones mueven adelante
                target[0] = original[0];
                target[1] = original[1];
                target[2] = original[2] - 1;
            } else { // Piezas fila 7
                // Mover atrás 1 o 2 casillas
                target[0] = original[0];
                target[1] = original[1];
                target[2] = original[2] - 1 - (int)(Math.random() * 2);
            }
            
            // Asegurar que no salga del tablero
            if (target[2] < 0.5f) target[2] = 0.5f;
            if (target[2] > 7.5f) target[2] = 7.5f;
            
            pieceTargetPositions.set(pieceIndex, target);
            pieceMovementStartTimes.set(pieceIndex, currentTime + (long)(Math.random() * 500));
        }
    }
    
    private float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @Override
    public void dispose(GLAutoDrawable drawable) {
        // nothing special
    }

    @Override
    public void display(GLAutoDrawable drawable) {
        GL2 gl = drawable.getGL().getGL2();
        gl.glClear(GL2.GL_COLOR_BUFFER_BIT | GL2.GL_DEPTH_BUFFER_BIT);

        // Actualizar animaciones de piezas
        updatePieceAnimations();

        // Calculate direction vector from yaw/pitch
        float radYaw = (float) Math.toRadians(yaw);
        float radPitch = (float) Math.toRadians(pitch);
        dirX = (float) (Math.sin(radYaw) * Math.cos(radPitch));
        dirY = (float) (Math.sin(radPitch));
        dirZ = (float) (-Math.cos(radYaw) * Math.cos(radPitch));

        // projection
        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glLoadIdentity();
        glu.gluPerspective(60, (double) WIDTH / HEIGHT, 0.1, 100);

        // modelview + camera
        gl.glMatrixMode(GL2.GL_MODELVIEW);
        gl.glLoadIdentity();
        glu.gluLookAt(
                camX, camY, camZ,
                camX + dirX, camY + dirY, camZ + dirZ,
                0, 1, 0
        );

        // 1) REFLECTION: draw mirrored scene below the board with blending
        if (reflectionEnabled) {
            drawReflection(gl);
        }

        // 2) NORMAL SCENE
        drawBoard(gl);
        drawPieces(gl);

        // 3) SHADOWS: planar shadows of pieces on the board (project onto y=0)
        drawShadows(gl);

        gl.glFlush();
    }

    // -------------------------
    // Reflection (mirror) code - MEJORADO
    // -------------------------
    private void drawReflection(GL2 gl) {
        gl.glEnable(GL2.GL_BLEND);
        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
        
        gl.glEnable(GL2.GL_POLYGON_OFFSET_FILL);
        gl.glPolygonOffset(1.0f, 1.0f);
        
        gl.glPushMatrix();
        gl.glScalef(1f, -1f, 1f);
        gl.glTranslatef(0f, -0.001f, 0f);
        
        gl.glDisable(GL2.GL_LIGHTING);
        
        // Reflejo más sutil y con gradiente
        gl.glBegin(GL2.GL_QUADS);
        gl.glColor4f(0.1f, 0.1f, 0.15f, 0.15f); // Azulado muy sutil
        gl.glVertex3f(0f, 0f, 0f);
        gl.glVertex3f(8f, 0f, 0f);
        gl.glColor4f(0.05f, 0.05f, 0.1f, 0.08f); // Más transparente en el otro lado
        gl.glVertex3f(8f, 0f, 8f);
        gl.glVertex3f(0f, 0f, 8f);
        gl.glEnd();
        
        gl.glEnable(GL2.GL_LIGHTING);
        gl.glPopMatrix();
        
        gl.glDisable(GL2.GL_POLYGON_OFFSET_FILL);
        gl.glDisable(GL2.GL_BLEND);
    }

    // -------------------------
    // Shadows (planar projection) - MEJORADO
    // -------------------------
    private void drawShadows(GL2 gl) {
        float[] plane = {0f, 1f, 0f, 0f};
        float[] shadowMat = new float[16];
        makeShadowMatrix(shadowMat, lightPos, plane);

        gl.glPushAttrib(GL2.GL_ENABLE_BIT | GL2.GL_COLOR_BUFFER_BIT | GL2.GL_POLYGON_BIT);
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glDisable(GL2.GL_TEXTURE_2D);

        gl.glEnable(GL2.GL_POLYGON_OFFSET_FILL);
        gl.glPolygonOffset(-1.5f, -1.5f); // Ajustado para mejor visualización

        // Sombra más suave y difusa
        gl.glColor4f(0.1f, 0.1f, 0.1f, 0.3f);

        gl.glPushMatrix();
        gl.glMultMatrixf(shadowMat, 0);
        
        // Dibujar solo sombras de piezas (sin tablero)
        drawPiecesNoTexture(gl);
        
        gl.glPopMatrix();

        gl.glDisable(GL2.GL_POLYGON_OFFSET_FILL);
        gl.glPopAttrib();

        gl.glColor4f(1f, 1f, 1f, 1f);
    }

    private void makeShadowMatrix(float[] outMat, float[] light, float[] plane) {
        float A = plane[0], B = plane[1], C = plane[2], D = plane[3];
        float Lx = light[0], Ly = light[1], Lz = light[2], Lw = light[3];

        float dot = A*Lx + B*Ly + C*Lz + D*Lw;

        outMat[0]  = dot - Lx*A;
        outMat[4]  =      - Lx*B;
        outMat[8]  =      - Lx*C;
        outMat[12] =      - Lx*D;

        outMat[1]  =      - Ly*A;
        outMat[5]  = dot - Ly*B;
        outMat[9]  =      - Ly*C;
        outMat[13] =      - Ly*D;

        outMat[2]  =      - Lz*A;
        outMat[6]  =      - Lz*B;
        outMat[10] = dot - Lz*C;
        outMat[14] =      - Lz*D;

        outMat[3]  =      - Lw*A;
        outMat[7]  =      - Lw*B;
        outMat[11] =      - Lw*C;
        outMat[15] = dot - Lw*D;
    }

    // -------------------------
    // Drawing board & pieces - MEJORADO
    // -------------------------
    private void drawBoard(GL2 gl) {
        if (tableroTexture == null) {
            float size = 1.0f;
            boolean white = true;
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    if (white) gl.glColor3f(0.9f, 0.9f, 0.8f); // Blanco cálido
                    else gl.glColor3f(0.2f, 0.1f, 0.05f); // Negro cálido
                    gl.glBegin(GL2.GL_QUADS);
                    gl.glNormal3f(0, 1, 0);
                    gl.glVertex3f(x * size, 0f, z * size);
                    gl.glVertex3f((x + 1) * size, 0f, z * size);
                    gl.glVertex3f((x + 1) * size, 0f, (z + 1) * size);
                    gl.glVertex3f(x * size, 0f, (z + 1) * size);
                    gl.glEnd();
                    white = !white;
                }
                white = !white;
            }
            return;
        }

        // Tablero con textura y propiedades reflectivas
        gl.glEnable(GL2.GL_TEXTURE_2D);
        tableroTexture.enable(gl);
        tableroTexture.bind(gl);
        
        // Configurar material para reflejo vidrioso
        float[] boardSpec = {0.7f, 0.7f, 0.7f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT, GL2.GL_SPECULAR, boardSpec, 0);
        gl.glMaterialf(GL2.GL_FRONT, GL2.GL_SHININESS, 80f);

        gl.glColor3f(1f, 1f, 1f);
        gl.glBegin(GL2.GL_QUADS);
        gl.glNormal3f(0, 1, 0);
        gl.glTexCoord2f(0f, 0f); gl.glVertex3f(0f, 0f, 0f);
        gl.glTexCoord2f(1f, 0f); gl.glVertex3f(8f, 0f, 0f);
        gl.glTexCoord2f(1f, 1f); gl.glVertex3f(8f, 0f, 8f);
        gl.glTexCoord2f(0f, 1f); gl.glVertex3f(0f, 0f, 8f);
        gl.glEnd();

        tableroTexture.disable(gl);
        gl.glDisable(GL2.GL_TEXTURE_2D);
        
        // Restaurar material original
        float[] defaultSpec = {0.8f, 0.8f, 0.8f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT, GL2.GL_SPECULAR, defaultSpec, 0);
        gl.glMaterialf(GL2.GL_FRONT, GL2.GL_SHININESS, 50f);
    }

    private void drawPieces(GL2 gl) {
        // NUEVO: Material para las piezas
        float[] pieceSpec = {0.5f, 0.5f, 0.5f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT, GL2.GL_SPECULAR, pieceSpec, 0);
        gl.glMaterialf(GL2.GL_FRONT, GL2.GL_SHININESS, 30f);
        
        if (maderaTexture != null) {
            gl.glEnable(GL2.GL_TEXTURE_2D);
            maderaTexture.enable(gl);
            maderaTexture.bind(gl);
        }

        // --- FILA 0 (piezas "grandes")
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            // Usar posición actualizada para piezas animadas
            float[] pos = getPiecePosition(x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            int tipo = x % 3;
            switch (tipo) {
                case 0: 
                    drawTexturedCube(gl, 0.5f);
                    drawSphereHead(gl, 0.3f, 0.5f); // NUEVO: cabeza esférica
                    break;
                case 1: 
                    drawTexturedCone(gl, 0.35f, 0.7f);
                    drawSphereHead(gl, 0.2f, 0.7f); // NUEVO: cabeza esférica
                    break;
                default: 
                    drawTexturedCylinder(gl, 0.28f, 0.8f);
                    drawSphereHead(gl, 0.25f, 0.8f); // NUEVO: cabeza esférica
                    break;
            }
            gl.glPopMatrix();
        }

        // --- FILA 1 (peones blancos)
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(8 + x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            drawTexturedCylinder(gl, 0.25f, 0.6f);
            drawSphereHead(gl, 0.15f, 0.6f); // NUEVO: cabeza esférica
            gl.glPopMatrix();
        }

        // --- FILA 6 (peones negros)
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(16 + x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            drawTexturedCylinder(gl, 0.25f, 0.6f);
            drawSphereHead(gl, 0.15f, 0.6f); // NUEVO: cabeza esférica
            gl.glPopMatrix();
        }

        // --- FILA 7 (piezas grandes otra vez)
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(24 + x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            int tipo = x % 3;
            switch (tipo) {
                case 0: 
                    drawTexturedCylinder(gl, 0.3f, 1.0f);
                    drawSphereHead(gl, 0.25f, 1.0f); // NUEVO: cabeza esférica
                    break;
                case 1: 
                    drawTexturedCone(gl, 0.4f, 0.9f);
                    drawSphereHead(gl, 0.25f, 0.9f); // NUEVO: cabeza esférica
                    break;
                default: 
                    drawTexturedCube(gl, 0.45f);
                    drawSphereHead(gl, 0.3f, 0.45f); // NUEVO: cabeza esférica
                    break;
            }
            gl.glPopMatrix();
        }

        if (maderaTexture != null) {
            maderaTexture.disable(gl);
            gl.glDisable(GL2.GL_TEXTURE_2D);
        }
        
        // Restaurar material original
        float[] defaultSpec = {0.8f, 0.8f, 0.8f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT, GL2.GL_SPECULAR, defaultSpec, 0);
        gl.glMaterialf(GL2.GL_FRONT, GL2.GL_SHININESS, 50f);
    }
    
    // NUEVO: Obtener posición actual de pieza (para animación)
    private float[] getPiecePosition(int index) {
        if (index < piecePositions.size()) {
            float[] pos = piecePositions.get(index);
            return new float[]{pos[0], pos[1], pos[2]};
        }
        // Fallback a posición original
        int originalIndex = index % pieceOriginalPositions.size();
        return pieceOriginalPositions.get(originalIndex);
    }
    
    // NUEVO: Dibujar cabeza esférica
    private void drawSphereHead(GL2 gl, float radius, float baseHeight) {
        gl.glPushMatrix();
        gl.glTranslatef(0f, baseHeight + radius * 0.8f, 0f); // Colocar encima de la pieza
        
        // Material para la cabeza
        float[] headSpec = {0.8f, 0.8f, 0.8f, 1f};
        gl.glMaterialfv(GL2.GL_FRONT, GL2.GL_SPECULAR, headSpec, 0);
        gl.glMaterialf(GL2.GL_FRONT, GL2.GL_SHININESS, 60f);
        
        // Dibujar esfera usando GLUT
        glut.glutSolidSphere(radius, 16, 16);
        
        gl.glPopMatrix();
    }

    private void drawPiecesNoTexture(GL2 gl) {
        // --- FILA 0
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            int tipo = x % 3;
            switch (tipo) {
                case 0:
                    drawCubeNoTexture(gl, 0.5f);
                    break;
                case 1:
                    drawConeNoTexture(gl, 0.35f, 0.7f);
                    break;
                default:
                    drawCylinderNoTexture(gl, 0.28f, 0.8f);
                    break;
            }
            gl.glPopMatrix();
        }

        // pawns row 1
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(8 + x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            drawCylinderNoTexture(gl, 0.25f, 0.6f);
            gl.glPopMatrix();
        }

        // pawns row 6
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(16 + x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            drawCylinderNoTexture(gl, 0.25f, 0.6f);
            gl.glPopMatrix();
        }

        // row 7
        for (int x = 0; x < 8; x++) {
            gl.glPushMatrix();
            float[] pos = getPiecePosition(24 + x);
            gl.glTranslatef(pos[0], pos[1], pos[2]);
            int tipo = x % 3;
            switch (tipo) {
                case 0: drawCylinderNoTexture(gl, 0.3f, 1.0f); break;
                case 1: drawConeNoTexture(gl, 0.4f, 0.9f); break;
                default: drawCubeNoTexture(gl, 0.45f); break;
            }
            gl.glPopMatrix();
        }
    }

    private void drawCylinderNoTexture(GL2 gl, float radius, float height) {
        gl.glPushMatrix();
        gl.glRotatef(-90f, 1f, 0f, 0f);
        com.jogamp.opengl.glu.GLUquadric quad = glu.gluNewQuadric();
        glu.gluQuadricTexture(quad, false);
        glu.gluQuadricNormals(quad, GLU.GLU_SMOOTH);
        glu.gluCylinder(quad, radius, radius, height, 24, 4);
        gl.glPushMatrix();
        gl.glTranslatef(0, 0, height);
        glu.gluDisk(quad, 0.0, radius, 24, 1);
        gl.glPopMatrix();
        glu.gluDisk(quad, 0.0, radius, 24, 1);
        glu.gluDeleteQuadric(quad);
        gl.glPopMatrix();
    }
    
    private void drawConeNoTexture(GL2 gl, float baseRadius, float height) {
        gl.glPushMatrix();
        gl.glRotatef(-90f, 1f, 0f, 0f);
        com.jogamp.opengl.glu.GLUquadric quad = glu.gluNewQuadric();
        glu.gluQuadricTexture(quad, false);
        glu.gluQuadricNormals(quad, GLU.GLU_SMOOTH);
        glu.gluCylinder(quad, baseRadius, 0.0f, height, 24, 4);
        gl.glPushMatrix();
        gl.glRotatef(180f, 1f, 0f, 0f);
        glu.gluDisk(quad, 0.0, baseRadius, 24, 1);
        gl.glPopMatrix();
        glu.gluDeleteQuadric(quad);
        gl.glPopMatrix();
    }
    
    private void drawCubeNoTexture(GL2 gl, float halfSize) {
        float s = halfSize;
        gl.glBegin(GL2.GL_QUADS);
        // front
        gl.glNormal3f(0,0,1);
        gl.glVertex3f(-s,-s,s); gl.glVertex3f(s,-s,s); gl.glVertex3f(s,s,s); gl.glVertex3f(-s,s,s);
        // back
        gl.glNormal3f(0,0,-1);
        gl.glVertex3f(s,-s,-s); gl.glVertex3f(-s,-s,-s); gl.glVertex3f(-s,s,-s); gl.glVertex3f(s,s,-s);
        // left
        gl.glNormal3f(-1,0,0);
        gl.glVertex3f(-s,-s,-s); gl.glVertex3f(-s,-s,s); gl.glVertex3f(-s,s,s); gl.glVertex3f(-s,s,-s);
        // right
        gl.glNormal3f(1,0,0);
        gl.glVertex3f(s,-s,s); gl.glVertex3f(s,-s,-s); gl.glVertex3f(s,s,-s); gl.glVertex3f(s,s,s);
        // top
        gl.glNormal3f(0,1,0);
        gl.glVertex3f(-s,s,s); gl.glVertex3f(s,s,s); gl.glVertex3f(s,s,-s); gl.glVertex3f(-s,s,-s);
        // bottom
        gl.glNormal3f(0,-1,0);
        gl.glVertex3f(-s,-s,-s); gl.glVertex3f(s,-s,-s); gl.glVertex3f(s,-s,s); gl.glVertex3f(-s,-s,s);
        gl.glEnd();
    }

    private void drawTexturedCylinder(GL2 gl, float radius, float height) {
        gl.glPushMatrix();
        gl.glRotatef(-90f, 1f, 0f, 0f);
        com.jogamp.opengl.glu.GLUquadric quad = glu.gluNewQuadric();
        glu.gluQuadricTexture(quad, true);
        glu.gluQuadricNormals(quad, GLU.GLU_SMOOTH);
        glu.gluCylinder(quad, radius, radius, height, 24, 4);
        gl.glPushMatrix();
        gl.glTranslatef(0, 0, height);
        glu.gluDisk(quad, 0.0, radius, 24, 1);
        gl.glPopMatrix();
        glu.gluDisk(quad, 0.0, radius, 24, 1);
        glu.gluDeleteQuadric(quad);
        gl.glPopMatrix();
    }

    private void drawTexturedCone(GL2 gl, float baseRadius, float height) {
        gl.glPushMatrix();
        gl.glRotatef(-90f, 1f, 0f, 0f);
        com.jogamp.opengl.glu.GLUquadric quad = glu.gluNewQuadric();
        glu.gluQuadricTexture(quad, true);
        glu.gluQuadricNormals(quad, GLU.GLU_SMOOTH);
        glu.gluCylinder(quad, baseRadius, 0.0f, height, 24, 4);
        gl.glPushMatrix();
        gl.glRotatef(180f, 1f, 0f, 0f);
        glu.gluDisk(quad, 0.0, baseRadius, 24, 1);
        gl.glPopMatrix();
        glu.gluDeleteQuadric(quad);
        gl.glPopMatrix();
    }

    private void drawTexturedCube(GL2 gl, float halfSize) {
        float s = halfSize;
        gl.glBegin(GL2.GL_QUADS);
        // Front (z +)
        gl.glNormal3f(0, 0, 1);
        gl.glTexCoord2f(0, 0); gl.glVertex3f(-s, -s,  s);
        gl.glTexCoord2f(1, 0); gl.glVertex3f( s, -s,  s);
        gl.glTexCoord2f(1, 1); gl.glVertex3f( s,  s,  s);
        gl.glTexCoord2f(0, 1); gl.glVertex3f(-s,  s,  s);
        // Back (z -)
        gl.glNormal3f(0, 0, -1);
        gl.glTexCoord2f(0, 0); gl.glVertex3f( s, -s, -s);
        gl.glTexCoord2f(1, 0); gl.glVertex3f(-s, -s, -s);
        gl.glTexCoord2f(1, 1); gl.glVertex3f(-s,  s, -s);
        gl.glTexCoord2f(0, 1); gl.glVertex3f( s,  s, -s);
        // Left (x -)
        gl.glNormal3f(-1, 0, 0);
        gl.glTexCoord2f(0, 0); gl.glVertex3f(-s, -s, -s);
        gl.glTexCoord2f(1, 0); gl.glVertex3f(-s, -s,  s);
        gl.glTexCoord2f(1, 1); gl.glVertex3f(-s,  s,  s);
        gl.glTexCoord2f(0, 1); gl.glVertex3f(-s,  s, -s);
        // Right (x +)
        gl.glNormal3f(1, 0, 0);
        gl.glTexCoord2f(0, 0); gl.glVertex3f( s, -s,  s);
        gl.glTexCoord2f(1, 0); gl.glVertex3f( s, -s, -s);
        gl.glTexCoord2f(1, 1); gl.glVertex3f( s,  s, -s);
        gl.glTexCoord2f(0, 1); gl.glVertex3f( s,  s,  s);
        // Top (y +)
        gl.glNormal3f(0, 1, 0);
        gl.glTexCoord2f(0, 0); gl.glVertex3f(-s,  s,  s);
        gl.glTexCoord2f(1, 0); gl.glVertex3f( s,  s,  s);
        gl.glTexCoord2f(1, 1); gl.glVertex3f( s,  s, -s);
        gl.glTexCoord2f(0, 1); gl.glVertex3f(-s,  s, -s);
        // Bottom (y -)
        gl.glNormal3f(0, -1, 0);
        gl.glTexCoord2f(0, 0); gl.glVertex3f(-s, -s, -s);
        gl.glTexCoord2f(1, 0); gl.glVertex3f( s, -s, -s);
        gl.glTexCoord2f(1, 1); gl.glVertex3f( s, -s,  s);
        gl.glTexCoord2f(0, 1); gl.glVertex3f(-s, -s,  s);
        gl.glEnd();
    }

    @Override public void reshape(GLAutoDrawable drawable, int x, int y, int w, int h) {}

    @Override public void keyTyped(KeyEvent e) {}

    @Override
    public void keyPressed(KeyEvent e) {
        float step = 0.25f;

        float forwardX = dirX;
        float forwardZ = dirZ;
        float fLen = (float)Math.sqrt(forwardX*forwardX + forwardZ*forwardZ);
        if (fLen == 0) fLen = 1;
        forwardX /= fLen; forwardZ /= fLen;
        float rightX = forwardZ;
        float rightZ = -forwardX;

        float newCamX = camX;
        float newCamZ = camZ;
        float newCamY = camY;

        switch (e.getKeyCode()) {
            case KeyEvent.VK_W:
                newCamX += forwardX * step;
                newCamZ += forwardZ * step;
                break;
            case KeyEvent.VK_S:
                newCamX -= forwardX * step;
                newCamZ -= forwardZ * step;
                break;
            case KeyEvent.VK_A:
                newCamX += rightX * step;
                newCamZ += rightZ * step;
                break;
            case KeyEvent.VK_D:
                newCamX -= rightX * step;
                newCamZ -= rightZ * step;
                break;
            case KeyEvent.VK_Q:
                newCamY += step;
                break;
            case KeyEvent.VK_E:
                newCamY -= step;
                break;
            case KeyEvent.VK_LEFT:
                yaw -= 5f;
                break;
            case KeyEvent.VK_RIGHT:
                yaw += 5f;
                break;
            case KeyEvent.VK_UP:
                pitch += 3f;
                break;
            case KeyEvent.VK_DOWN:
                pitch -= 3f;
                break;
            // NUEVO: Tecla para alternar reflejo
            case KeyEvent.VK_R:
                reflectionEnabled = !reflectionEnabled;
                System.out.println("Reflection " + (reflectionEnabled ? "enabled" : "disabled"));
                break;
        }

        if (pitch > 89f) pitch = 89f;
        if (pitch < -89f) pitch = -89f;

        // MEJORADA: Detección de colisión con tablero y piezas
        if (!checkCollision(newCamX, newCamZ, newCamY)) {
            camX = newCamX;
            camZ = newCamZ;
        }
        
        // MEJORADA: Colisión vertical con tablero
        if (newCamY < 0.3f) {
            newCamY = 0.3f; // No pasar a través del tablero
        }
        camY = newCamY;

        repaint();
    }

    // MEJORADA: Detección de colisión con tablero y piezas
    private boolean checkCollision(float x, float z, float y) {
        float playerRadius = 0.25f;
        
        // 1. Colisión con piezas
        for (float[] p : piecePositions) {
            float px = p[0], pz = p[2], pr = p[3];
            float dx = x - px;
            float dz = z - pz;
            float dist2 = dx*dx + dz*dz;
            float minDist = playerRadius + pr;
            if (dist2 < minDist*minDist) return true;
        }
        
        // 2. Colisión con bordes del tablero (más estricto)
        float margin = playerRadius + 0.1f; // Margen de seguridad
        if (x < margin || x > 8.0f - margin || z < margin || z > 8.0f - margin) {
            return true;
        }
        
        // 3. Colisión con altura del tablero
        if (y < 0.5f && (x > 0 && x < 8 && z > 0 && z < 8)) {
            return true;
        }
        
        return false;
    }

    @Override public void keyReleased(KeyEvent e) {}

    @Override
    public void mousePressed(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) {
            dragging = true;
            lastMouseX = e.getX();
            lastMouseY = e.getY();
        }
        this.requestFocusInWindow();
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        dragging = false;
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (!dragging) return;
        int mx = e.getX();
        int my = e.getY();
        int dx = mx - lastMouseX;
        int dy = my - lastMouseY;

        yaw += dx * MOUSE_SENS;
        pitch -= dy * MOUSE_SENS;

        if (pitch > 89f) pitch = 89f;
        if (pitch < -89f) pitch = -89f;

        lastMouseX = mx;
        lastMouseY = my;

        repaint();
    }

    @Override public void mouseMoved(MouseEvent e) {}
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            MainChess panel = new MainChess();
            panel.setPreferredSize(new Dimension(WIDTH, HEIGHT));

            JFrame frame = new JFrame("Chess 3D");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(panel);
            frame.pack();
            frame.setVisible(true);

            FPSAnimator animator = new FPSAnimator(panel, FPS, true);
            animator.start();
        });
    }
}