import {Scene,OrthographicCamera,WebGLRenderer,Mesh,BufferGeometry,Float32BufferAttribute,MeshStandardMaterial,DoubleSide,DirectionalLight,HemisphereLight,Group,Color} from 'three';
// Folhas de papel com uma dobra central; só redesenha ao mover o cursor ou redimensionar.
function blade(size,span,color,bend){
 const g=new BufferGeometry(),pos=[],faces=[],colors=[];
 for(let i=0;i<=42;i++){
   const t=i/42, w=span*Math.sin(t*Math.PI)**0.78;
   for(let j=0;j<5;j++){
     const a=(j-2)/2;
     pos.push(a*w+bend*t*t,size*(t-.45),w*(.24*Math.abs(a)-.22*a*a+.16*a)-.42*t*t+.22*Math.sin(t*3));
     const c=new Color(color).multiplyScalar((j===2?1.35:j<2?.86:1.02)*(.55+t*.65));colors.push(c.r,c.g,c.b);
     if(i&&j){let k=i*5+j;faces.push(k-6,k-5,k,k-6,k,k-1)}
   }
 }
 g.setAttribute('position',new Float32BufferAttribute(pos,3));g.setAttribute('color',new Float32BufferAttribute(colors,3));g.setIndex(faces);g.computeVertexNormals();
 return new Mesh(g,new MeshStandardMaterial({vertexColors:true,side:DoubleSide,roughness:.92}));
}
export function plant(el){
 const canvas=document.createElement('canvas');const context=canvas.getContext('webgl2',{alpha:true,antialias:true});if(!context)return;
 const renderer=new WebGLRenderer({canvas,context,alpha:true,antialias:true});renderer.setPixelRatio(Math.min(devicePixelRatio,1.5));el.appendChild(canvas);
 const scene=new Scene(),camera=new OrthographicCamera(-3,3,3,-3,.1,30);camera.position.z=9;
 const group=new Group();scene.add(group,new HemisphereLight(0xfffdeb,0xdce6b4,1.68));const sun=new DirectionalLight(0xfff2cf,2);sun.position.set(-3,6,5);scene.add(sun);
 const shapes=[[1.38,1.12,-.48,3.7,.65,0x79975a,.12],[1.72,.24,-1.06,3.35,.58,0xb4c36b,.22],[-1.35,-.15,.62,3.6,.7,0x638553,-.23],[-1.54,-1.35,1.22,3.6,.65,0x9eb965,-.25],[1.48,-1.43,-1.18,2.53,.54,0x406343,.14],[-1.4,1.69,.36,2.1,.4,0xc1c878,-.05]];
 shapes.forEach(([x,y,r,h,w,c,b],i)=>{const leaf=blade(h,w,c,b);leaf.position.set(x,y,-i*.45);leaf.rotation.z=r;leaf.rotation.y=i%2?-.45:.41;group.add(leaf)});
 const draw=()=>renderer.render(scene,camera);let frame=0;const resize=()=>{const w=el.clientWidth,h=el.clientHeight;if(!h)return;renderer.setSize(w,h,false);camera.right=3.44*w/h;camera.left=-camera.right;camera.top=3.44;camera.bottom=-3.44;camera.updateProjectionMatrix();draw()};const ro=new ResizeObserver(()=>{cancelAnimationFrame(frame);frame=requestAnimationFrame(resize)});ro.observe(el);
 const move=e=>{group.rotation.y=.42*(e.clientX/innerWidth-.5);group.rotation.x=.22*(e.clientY/innerHeight-.5);draw()};window.addEventListener('pointermove',move,{passive:true});
 return ()=>{window.removeEventListener('pointermove',move);ro.disconnect();cancelAnimationFrame(frame);group.children.forEach(o=>{o.geometry.dispose();o.material.dispose()});renderer.dispose();canvas.remove()};
}