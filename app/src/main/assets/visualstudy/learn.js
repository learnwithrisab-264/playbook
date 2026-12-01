// Learning helpers on top of the video search:
//  - Try it yourself: a free interactive PhET simulation for the concept (move sliders, see why)
//  - What you need first: 1–3 prerequisite concepts, so you can step back one level
//  - Your style: channels you watch to the end rank higher, ones you skip rank lower
(function () {
  const phet = (slug) => `https://phet.colorado.edu/sims/html/${slug}/latest/${slug}_en.html`;

  // [test on "topic + concept name", simulation title, PhET slug]. First match wins, so specific first.
  const SIMS = [
    [/projectile/, "Projectile Motion", "projectile-motion"],
    [/friction/, "Friction", "friction"],
    [/newton|free.?body|force(s)? and motion|pulley/, "Forces and Motion", "forces-and-motion-basics"],
    [/collision|momentum|impulse/, "Collision Lab", "collision-lab"],
    [/work.*energy|energy conservation|kinetic energy|potential energy|power\b/, "Energy Skate Park", "energy-skate-park"],
    [/kepler/, "Kepler's Laws", "keplers-laws"],
    [/orbit|satellite|planet|solar system/, "Gravity and Orbits", "gravity-and-orbits"],
    [/gravitation|gravity|universal law/, "Gravity Force Lab", "gravity-force-lab"],
    [/pendulum/, "Pendulum Lab", "pendulum-lab"],
    [/simple harmonic|shm|oscillat|spring/, "Masses and Springs", "masses-and-springs"],
    [/hooke|elasticity|young.?s modulus/, "Hooke's Law", "hookes-law"],
    [/standing wave|string|normal mode|pipe/, "Wave on a String", "wave-on-a-string"],
    [/fourier/, "Fourier: Making Waves", "fourier-making-waves"],
    [/interference|ydse|young.?s double|diffraction|superposition|beats/, "Wave Interference", "wave-interference"],
    [/sound|doppler/, "Sound Waves", "sound-waves"],
    [/wave/, "Waves Intro", "waves-intro"],
    [/total internal|refraction|snell|prism|bending/, "Bending Light", "bending-light"],
    [/lens|mirror|optics/, "Geometric Optics", "geometric-optics"],
    [/electromagnetic induction|faraday|lenz|induced emf|generator/, "Faraday's Electromagnetic Lab", "faradays-electromagnetic-lab"],
    [/alternating current|\bac\b|lcr|inductor/, "Circuit Construction Kit: AC", "circuit-construction-kit-ac"],
    [/kirchhoff|dc circuit|wheatstone|potentiometer|meter bridge|series|parallel/, "Circuit Construction Kit: DC", "circuit-construction-kit-dc"],
    [/resistivity|resistance/, "Resistance in a Wire", "resistance-in-a-wire"],
    [/ohm|current electricity|electric current/, "Ohm's Law", "ohms-law"],
    [/capacitor|capacitance/, "Capacitor Lab", "capacitor-lab-basics"],
    [/coulomb/, "Coulomb's Law", "coulombs-law"],
    [/electric field|electric potential|equipotential|gauss|charge/, "Charges and Fields", "charges-and-fields"],
    [/magnet|electromagnet|solenoid|biot|ampere/, "Magnets and Electromagnets", "magnets-and-electromagnets"],
    [/fluid|pressure|bernoulli|pascal/, "Under Pressure", "under-pressure"],
    [/buoyan|archimedes|density|float/, "Buoyancy", "buoyancy"],
    [/kinetic theory|gas law|ideal gas|real gas|boyle|charles/, "Gas Properties", "gas-properties"],
    [/diffusion|effusion|graham/, "Diffusion", "diffusion"],
    [/states of matter|phase|melting|boiling/, "States of Matter", "states-of-matter"],
    [/heat|thermal|thermodynamic|calorimetry/, "Energy Forms and Changes", "energy-forms-and-changes"],
    [/black ?body|radiation|wien|stefan/, "Blackbody Spectrum", "blackbody-spectrum"],
    [/bohr|hydrogen atom|atomic spectr|spectral line/, "Models of the Hydrogen Atom", "models-of-the-hydrogen-atom"],
    [/rutherford|alpha scattering|nucleus/, "Rutherford Scattering", "rutherford-scattering"],
    [/isotope|atomic mass/, "Isotopes and Atomic Mass", "isotopes-and-atomic-mass"],
    [/atom|electronic configuration|proton|neutron/, "Build an Atom", "build-an-atom"],
    [/vsepr|hybridi[sz]ation|molecular shape|geometry of molecule|shape/, "Molecule Shapes", "molecule-shapes"],
    [/polarity|dipole|electronegativ/, "Molecule Polarity", "molecule-polarity"],
    [/bond/, "Build a Molecule", "build-a-molecule"],
    [/\bph\b|acid|base|buffer|ionic equilibrium/, "pH Scale", "ph-scale"],
    [/molarity|concentration|solution|colligative/, "Molarity", "molarity"],
    [/beer|absorbance|colorimetry/, "Beer's Law Lab", "beers-law-lab"],
    [/balancing|chemical equation|stoichiometry|limiting reagent|mole concept/, "Balancing Chemical Equations", "balancing-chemical-equations"],
    [/derivative|integral|integration|calculus|maxima|minima|tangent|area between curves|monoton/, "Calculus Grapher", "calculus-grapher"],
    [/quadratic|parabola/, "Graphing Quadratics", "graphing-quadratics"],
    [/straight line|slope|linear equation/, "Graphing Lines", "graphing-lines"],
    [/trig|sine|cosine|unit circle/, "Trig Tour", "trig-tour"],
    [/vector|dot product|cross product|relative velocity/, "Vector Addition", "vector-addition"],
    [/probability|binomial distribution/, "Plinko Probability", "plinko-probability"],
    [/greenhouse|climate/, "Greenhouse Effect", "greenhouse-effect"],
    [/colou?r vision|light colou?r/, "Color Vision", "color-vision"],
  ];

  // [test, prerequisites]. Each prerequisite is something you can search straight away.
  const PREREQS = [
    [/fourier/, ["Complex numbers", "Sine and cosine waves"]],
    [/electromagnetic induction|faraday|lenz/, ["Magnetic flux", "Magnetic field of a current"]],
    [/alternating current|lcr|\bac circuit/, ["Electromagnetic induction", "Capacitors", "Phasors"]],
    [/capacitor/, ["Electric potential", "Electric field"]],
    [/gauss/, ["Electric flux", "Electric field and Coulomb's law"]],
    [/electric potential/, ["Electric field", "Work and energy"]],
    [/charged particle in a magnetic|lorentz/, ["Cross product of vectors", "Circular motion"]],
    [/magnetic field of current|biot|ampere/, ["Cross product of vectors", "Electric current"]],
    [/rolling|rotational dynamics|torque|moment of inertia/, ["Cross product of vectors", "Newton's laws of motion", "Centre of mass"]],
    [/simple harmonic|shm/, ["Circular motion", "Hooke's law"]],
    [/kepler|orbit|gravitation/, ["Circular motion", "Newton's laws of motion"]],
    [/circular motion/, ["Vectors", "Newton's laws of motion"]],
    [/projectile/, ["Vectors", "Equations of motion"]],
    [/doppler|standing wave|beats/, ["Wave motion", "Superposition of waves"]],
    [/interference|ydse|diffraction/, ["Wave motion", "Superposition of waves"]],
    [/photoelectric/, ["Photons and E = hf", "Electromagnetic spectrum"]],
    [/de broglie|matter wave/, ["Photoelectric effect", "Wave motion"]],
    [/bohr|atomic spectr/, ["Coulomb's law", "Circular motion"]],
    [/semiconductor|transistor|diode|p-n junction/, ["Energy bands in solids", "Electric current"]],
    [/thermodynamic/, ["Kinetic theory of gases", "Work done by a gas"]],
    [/special relativity/, ["Speed of light", "Frames of reference"]],
    [/black hole/, ["Gravitation", "Escape velocity"]],
    [/area between curves/, ["Definite integrals", "Graphs of functions"]],
    [/differential equation/, ["Integration", "Derivatives"]],
    [/integration|integral/, ["Derivatives", "Limits"]],
    [/maxima|minima|monoton|tangent|normal/, ["Derivatives", "Graphs of functions"]],
    [/derivative|differentiab/, ["Limits", "Functions and graphs"]],
    [/continuity/, ["Limits"]],
    [/limit/, ["Functions and graphs"]],
    [/locus|argand|complex|roots of unity|de moivre|\bomega\b|ω/, ["Complex numbers basics", "Polar form of complex numbers", "Unit circle trigonometry"]],
    [/binomial/, ["Permutations and combinations"]],
    [/probability|bayes/, ["Permutations and combinations", "Sets"]],
    [/determinant|matri/, ["Systems of linear equations"]],
    [/parabola|ellipse|hyperbola|conic/, ["Straight lines", "Circles in coordinate geometry"]],
    [/triple product|cross product|dot product/, ["Vectors"]],
    [/3d lines|planes/, ["Vectors", "Dot product"]],
    [/inverse trig/, ["Unit circle trigonometry", "Inverse functions"]],
    [/hybridi[sz]ation|vsepr|molecular orbital/, ["Atomic orbitals", "Chemical bonding"]],
    [/chemical bonding/, ["Electronic configuration"]],
    [/quantum number/, ["Bohr model"]],
    [/ionic equilibrium|\bph\b|buffer|ksp/, ["Chemical equilibrium", "Mole concept"]],
    [/chemical equilibrium/, ["Chemical kinetics", "Mole concept"]],
    [/electrochem/, ["Redox reactions", "Gibbs free energy"]],
    [/kinetics/, ["Concentration terms", "Mole concept"]],
    [/colligative/, ["Concentration terms", "Vapour pressure"]],
    [/coordination|crystal field/, ["d-orbitals", "Hybridisation"]],
    [/sn1|sn2|e1|e2|substitution|elimination/, ["Electronic effects in organic chemistry", "Carbocation stability"]],
    [/carbonyl|aldol|cannizzaro/, ["Electronic effects in organic chemistry", "Nucleophiles and electrophiles"]],
    [/isomer|stereo|chiral/, ["IUPAC nomenclature", "3D shapes of molecules"]],
    [/krebs/, ["Glycolysis", "Mitochondria structure"]],
    [/photosynthesis/, ["Chloroplast structure", "ATP and energy in cells"]],
    [/dna replication/, ["DNA structure"]],
    [/heart|blood/, ["Circulatory system basics"]],
  ];

  function text(topic, concept) { return `${topic || ""} ${concept?.name || ""}`.toLowerCase(); }

  function simFor(topic, concept) {
    const t = text(topic, concept);
    const hit = SIMS.find(([re]) => re.test(t));
    return hit ? { title: hit[1], url: phet(hit[2]) } : null;
  }

  function prereqsFor(topic, concept) {
    const t = text(topic, concept);
    const hit = PREREQS.find(([re]) => re.test(t));
    if (!hit) return [];
    // Never suggest what you are already looking at.
    return hit[1].filter((p) => !t.includes(p.toLowerCase()));
  }

  // ---- Your style: finished vs skipped, per channel ----
  const KEY = "channelTaste";
  function taste() { try { return JSON.parse(localStorage.getItem(KEY)) || {}; } catch { return {}; } }
  function note(channel, field) {
    if (!channel) return;
    const t = taste();
    const c = t[channel.toLowerCase()] || { done: 0, skip: 0 };
    c[field]++;
    t[channel.toLowerCase()] = c;
    try { localStorage.setItem(KEY, JSON.stringify(t)); } catch {}
  }
  function boost(channel) {
    const c = taste()[(channel || "").toLowerCase()];
    if (!c) return 0;
    return Math.max(-20, Math.min(24, c.done * 8 - c.skip * 5));
  }
  // Re-ranks results by your taste; marks channels you like.
  function personalise(results) {
    return results.map((v) => {
      const b = boost(v.channel);
      if (!b) return v;
      const reasons = b > 0 ? ["You finish this channel", ...(v.reasons || [])] : v.reasons;
      return { ...v, score: (v.score || 0) + b, reasons };
    }).sort((a, b) => (b.score || 0) - (a.score || 0));
  }

  window.Learn = {
    simFor, prereqsFor, personalise,
    finished: (channel) => note(channel, "done"),
    skipped: (channel) => note(channel, "skip"),
  };
})();
