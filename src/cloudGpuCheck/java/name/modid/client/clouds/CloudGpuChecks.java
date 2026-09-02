package name.modid.client.clouds;

import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import static org.lwjgl.opengl.GL33.*;

/** Actual production GLSL in an invisible OpenGL context. Does not open or control Minecraft. */
public final class CloudGpuChecks {
    private static final int WIDTH=1280, HEIGHT=720;
    private static final float RANGE=16384;
    private static int cloudProgram, compositeProgram, meshVao, meshVbo, screenVao, screenVbo;
    private static Target clouds, scene;
    private record Target(int framebuffer,int color,int depth) {}
    public static void main(String[] args) throws Exception {
        check(GLFW.glfwInit(), "GLFW initialization failed");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,GLFW.GLFW_OPENGL_CORE_PROFILE);
        long window=GLFW.glfwCreateWindow(WIDTH,HEIGHT,"Cloud GPU checks (hidden)",0,0);
        check(window!=0,"No OpenGL context");
        try {
            GLFW.glfwMakeContextCurrent(window); GL.createCapabilities();
            System.out.println("GPU: "+glGetString(GL_RENDERER));
            cloudProgram=program("block_clouds"); compositeProgram=program("cloud_composite");
            clouds=target(); scene=target();
            meshVao=glGenVertexArrays(); meshVbo=glGenBuffers();
            screenVao=glGenVertexArrays(); screenVbo=glGenBuffers();
            glBindVertexArray(screenVao); glBindBuffer(GL_ARRAY_BUFFER,screenVbo);
            glBufferData(GL_ARRAY_BUFFER,new float[]{-1,-1,0,0,0, 1,-1,0,1,0, 1,1,0,1,1, -1,-1,0,0,0, 1,1,0,1,1, -1,1,0,0,1},GL_STATIC_DRAW);
            attribute(0,3,5,0); attribute(1,2,5,3);
            glViewport(0,0,WIDTH,HEIGHT); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); glDisable(GL_CULL_FACE);
            depthChecks();
            colorChecks();
            recenterChecks();
            for (CloudField.Preset preset : new CloudField.Preset[]{CloudField.Preset.CUMULUS,CloudField.Preset.OVERCAST,CloudField.Preset.MIXED}) {
                for (boolean fast : new boolean[]{false,true}) {
                    var mesh=CloudMesh.build(new CloudMesh.Request(0,0,fast,preset.state()));
                    int vertices=upload(mesh.faces());
                    setupCloud(new Matrix4f().rotationX(-.30f),0,128,0);
                    glUniform2f(uniform(cloudProgram,"CloudFade"),2800,4096);
                    float brightness=CloudField.colorMultiplier(CloudField.sampleSky(0,0,-128,preset.state()).coverage(),0);
                    glUniform3f(uniform(cloudProgram,"CloudColor"),brightness,brightness,brightness);
                    glUniform3f(uniform(cloudProgram,"SkyColor"),.42f,.63f,.98f);
                    glUniform4f(uniform(cloudProgram,"FogColor"),.68f,.77f,.91f,1);
                    for(int i=0;i<15;i++) frame(vertices);
                    long[] samples=new long[30]; int query=glGenQueries();
                    for(int i=0;i<samples.length;i++) {
                        glBeginQuery(GL_TIME_ELAPSED,query); frame(vertices); glEndQuery(GL_TIME_ELAPSED);
                        samples[i]=glGetQueryObjecti64(query,GL_QUERY_RESULT);
                    }
                    glDeleteQueries(query); Arrays.sort(samples);
                    System.out.printf(Locale.ROOT,"%s %s: %d quads; GPU median %.3f ms, p95 %.3f ms (%dx%d, no terrain)%n",
                        preset.id,fast?"fast":"fancy",mesh.quads(),samples[15]/1e6,samples[28]/1e6,WIDTH,HEIGHT);
                    if(!fast) screenshot(preset.id);
                }
            }
            check(glGetError()==GL_NO_ERROR,"OpenGL error after render checks");
            System.out.println("Cloud GPU checks passed: production shaders, depth ordering, terrain occlusion and offscreen render.");
        } finally { GLFW.glfwDestroyWindow(window); GLFW.glfwTerminate(); }
    }
    private static int program(String name) throws Exception {
        int program=glCreateProgram();
        for(int type:new int[]{GL_VERTEX_SHADER,GL_FRAGMENT_SHADER}) {
            int shader=glCreateShader(type);
            glShaderSource(shader,Files.readString(Path.of("src/main/resources/assets/overcharged/shaders/core/"+name+(type==GL_VERTEX_SHADER?".vsh":".fsh"))));
            glCompileShader(shader); check(glGetShaderi(shader,GL_COMPILE_STATUS)!=0,glGetShaderInfoLog(shader));
            glAttachShader(program,shader); glDeleteShader(shader);
        }
        glBindAttribLocation(program,0,"Position"); glBindAttribLocation(program,1,"UV0"); glBindAttribLocation(program,2,"Color");
        glLinkProgram(program); check(glGetProgrami(program,GL_LINK_STATUS)!=0,glGetProgramInfoLog(program));
        return program;
    }
    private static Target target() {
        int framebuffer=glGenFramebuffers(),color=glGenTextures(),depth=glGenTextures();
        glBindFramebuffer(GL_FRAMEBUFFER,framebuffer);
        glBindTexture(GL_TEXTURE_2D,color);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,WIDTH,HEIGHT,0,GL_RGBA,GL_UNSIGNED_BYTE,(ByteBuffer)null);
        textureParameters(); glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,color,0);
        glBindTexture(GL_TEXTURE_2D,depth);
        glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT24,WIDTH,HEIGHT,0,GL_DEPTH_COMPONENT,GL_UNSIGNED_INT,(ByteBuffer)null);
        textureParameters(); glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,depth,0);
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE,"Incomplete framebuffer");
        return new Target(framebuffer,color,depth);
    }
    private static void textureParameters() {
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
    }
    private static void attribute(int location,int count,int stride,int offset) {
        glEnableVertexAttribArray(location); glVertexAttribPointer(location,count,GL_FLOAT,false,stride*4,offset*4L);
    }
    private static int upload(float[] faces) {
        int quads=faces.length/CloudMesh.FLOATS_PER_QUAD;
        FloatBuffer data=BufferUtils.createFloatBuffer(quads*6*9);
        for(int i=0;i<faces.length;i+=CloudMesh.FLOATS_PER_QUAD) for(int v:new int[]{0,1,2,0,2,3}) {
            data.put(faces[i+v*3]).put(faces[i+v*3+1]).put(faces[i+v*3+2]);
            data.put(faces[i+13]).put(faces[i+14]);
            data.put(faces[i+12]).put(faces[i+12]).put(faces[i+12]).put(.8f);
        }
        data.flip(); glBindVertexArray(meshVao); glBindBuffer(GL_ARRAY_BUFFER,meshVbo); glBufferData(GL_ARRAY_BUFFER,data,GL_STATIC_DRAW);
        attribute(0,3,9,0); attribute(1,2,9,3); attribute(2,4,9,5);
        return quads*6;
    }
    private static int uniform(int program,String name) {
        int location=glGetUniformLocation(program,name); check(location>=0,"Missing uniform "+name); return location;
    }
    private static void matrix(String name,Matrix4f matrix) {
        FloatBuffer data=BufferUtils.createFloatBuffer(16); matrix.get(data); glUniformMatrix4fv(uniform(cloudProgram,name),false,data);
    }
    private static void setupCloud(Matrix4f view,float x,float y,float z) {
        glUseProgram(cloudProgram);
        matrix("ModelViewMat",view); matrix("ProjMat",new Matrix4f().perspective((float)Math.toRadians(70),WIDTH/(float)HEIGHT,.05f,RANGE));
        glUniform3f(uniform(cloudProgram,"CloudOffset"),x,y,z);
        glUniform4f(uniform(cloudProgram,"LodRanges"),576,768,1536,2048);
        glUniform1f(uniform(cloudProgram,"DepthRange"),RANGE);
        glUniform1f(uniform(cloudProgram,"MeshBlend"),1); glUniform1i(uniform(cloudProgram,"MeshRole"),1);
    }
    private static void drawCloud(int vertices) {
        glBindFramebuffer(GL_FRAMEBUFFER,clouds.framebuffer); glClearColor(0,0,0,0); glClearDepth(1);
        glDepthMask(true); glDisable(GL_BLEND); glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        glUseProgram(cloudProgram); glBindVertexArray(meshVao); glDrawArrays(GL_TRIANGLES,0,vertices);
    }
    private static void composite(double terrainDepth) {
        glBindFramebuffer(GL_FRAMEBUFFER,scene.framebuffer); glClearColor(.42f,.63f,.98f,1); glClearDepth(terrainDepth);
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT); glUseProgram(compositeProgram);
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D,clouds.color); glUniform1i(uniform(compositeProgram,"CloudSampler"),0);
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D,clouds.depth); glUniform1i(uniform(compositeProgram,"CloudDepthSampler"),1);
        glUniform1f(uniform(compositeProgram,"DepthRange"),RANGE);
        Matrix4f sceneProjection=new Matrix4f().perspective((float)Math.toRadians(70),WIDTH/(float)HEIGHT,.05f,128);
        glUniform2f(uniform(compositeProgram,"SceneProjection"),sceneProjection.m22(),sceneProjection.m32());
        glEnable(GL_BLEND); glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        glBindVertexArray(screenVao); glDrawArrays(GL_TRIANGLES,0,6);
    }
    private static void frame(int vertices) { drawCloud(vertices); composite(1); }
    private static float[] plane(float depth,float shade) {
        return new float[]{-200,-200,-depth,200,-200,-depth,200,200,-depth,-200,200,-depth,shade,2,0};
    }
    private static byte[] center() {
        ByteBuffer pixel=BufferUtils.createByteBuffer(4); glReadPixels(WIDTH/2,HEIGHT/2,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);
        return new byte[]{pixel.get(0),pixel.get(1),pixel.get(2),pixel.get(3)};
    }
    private static void depthChecks() {
        setupCloud(new Matrix4f(),0,0,0);
        glUniform2f(uniform(cloudProgram,"CloudFade"),9000,12000);
        glUniform3f(uniform(cloudProgram,"CloudColor"),1,0,0); glUniform3f(uniform(cloudProgram,"SkyColor"),0,0,0);
        glUniform4f(uniform(cloudProgram,"FogColor"),0,0,0,1);
        float[] near=plane(3000,1),far=plane(3000.25f,.2f),both=new float[30];
        System.arraycopy(near,0,both,0,15); System.arraycopy(far,0,both,15,15);
        drawCloud(upload(both)); byte[] forward=center();
        System.arraycopy(far,0,both,0,15); System.arraycopy(near,0,both,15,15);
        drawCloud(upload(both)); check(Arrays.equals(forward,center()),"Distant depth depends on draw order");
        check((forward[0]&255)>5,"Depth probe drew no cloud");
        composite(.5); byte[] blocked=center(); composite(1); byte[] visible=center();
        check(!Arrays.equals(blocked,visible),"Clouds past terrain far plane disappeared");
        check(Math.abs((blocked[0]&255)-107)<=1,"Clouds leaked through terrain depth");
        System.out.println("PASS: 0.25-block depth separation at 3000 blocks, both draw orders; terrain/far-plane composition.");
    }
    private static byte[] pixels() {
        ByteBuffer data=BufferUtils.createByteBuffer(WIDTH*HEIGHT*4);
        glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,data);
        byte[] result=new byte[data.remaining()]; data.get(result); return result;
    }
    private static void colorChecks() {
        setupCloud(new Matrix4f(),0,0,0);
        glUniform2f(uniform(cloudProgram,"CloudFade"),9000,12000);
        glUniform3f(uniform(cloudProgram,"SkyColor"),0,0,0);
        glUniform4f(uniform(cloudProgram,"FogColor"),0,0,0,1);
        float[] face=plane(100,1); face[13]=0;
        int vertices=upload(face);
        glUniform3f(uniform(cloudProgram,"CloudColor"),1,1,1);
        drawCloud(vertices); byte[] sparse=center();
        float brightness=CloudField.colorMultiplier(1,0);
        glUniform3f(uniform(cloudProgram,"CloudColor"),brightness,brightness,brightness);
        drawCloud(vertices); byte[] dense=center();
        check((dense[0]&255)<(sparse[0]&255)*.7,"Dense cover did not darken rendered cloud colour");
        check(dense[3]==sparse[3],"Coverage darkening changed cloud opacity");
        System.out.println("PASS: coverage darkens actual shader output without changing opacity.");
    }
    private static void recenterChecks() {
        var state=CloudField.Preset.CUMULUS.state();
        int vertices=upload(CloudMesh.build(new CloudMesh.Request(0,0,false,state)).faces());
        setupCloud(new Matrix4f().rotationX(-.30f),0,128,0);
        glUniform2f(uniform(cloudProgram,"CloudFade"),2800,4096);
        glUniform3f(uniform(cloudProgram,"CloudColor"),1,1,1);
        glUniform3f(uniform(cloudProgram,"SkyColor"),.42f,.63f,.98f);
        glUniform4f(uniform(cloudProgram,"FogColor"),.68f,.77f,.91f,1);
        drawCloud(vertices); byte[] before=pixels();
        drawCloud(vertices); check(Arrays.equals(before,pixels()),"Static sky changes between frames");
        glUniform1f(uniform(cloudProgram,"MeshBlend"),.5f);
        glUniform1i(uniform(cloudProgram,"MeshRole"),0);
        drawCloud(vertices);
        glUniform1i(uniform(cloudProgram,"MeshRole"),1);
        glDrawArrays(GL_TRIANGLES,0,vertices);
        check(Arrays.equals(before,pixels()),"Complementary mesh fade creates holes or double surfaces");
        vertices=upload(CloudMesh.build(new CloudMesh.Request(48,0,false,state)).faces());
        setupCloud(new Matrix4f().rotationX(-.30f),48,128,0);
        drawCloud(vertices); byte[] after=pixels(); int changed=0;
        for(int i=0;i<before.length;i+=4) {
            if(Math.abs((before[i]&255)-(after[i]&255))>2 || Math.abs((before[i+1]&255)-(after[i+1]&255))>2
                || Math.abs((before[i+2]&255)-(after[i+2]&255))>2 || before[i+3]!=after[i+3]) changed++;
        }
        check(changed < WIDTH*HEIGHT*.005,"Recentering visibly replaces the sky: "+changed+" pixels");
        System.out.println("PASS: static frames identical; complementary mesh fade; recenter changed "+changed+" / "+(WIDTH*HEIGHT)+" pixels.");
    }
    private static void screenshot(String name) throws Exception {
        glBindFramebuffer(GL_FRAMEBUFFER,scene.framebuffer);
        ByteBuffer data=BufferUtils.createByteBuffer(WIDTH*HEIGHT*4); glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,data);
        BufferedImage image=new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<HEIGHT;y++) for(int x=0;x<WIDTH;x++) {
            int i=(y*WIDTH+x)*4;
            image.setRGB(x,HEIGHT-y-1,0xff000000|((data.get(i)&255)<<16)|((data.get(i+1)&255)<<8)|(data.get(i+2)&255));
        }
        Path root=Path.of("build/cloud-gpu-checks"); Files.createDirectories(root);
        ImageIO.write(image,"png",root.resolve(name+".png").toFile());
    }
    private static void check(boolean condition,String message) { if(!condition) throw new AssertionError(message); }
}
