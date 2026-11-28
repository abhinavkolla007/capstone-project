import { Activity, ShieldCheck, Database, Server } from "lucide-react";

const services = [
  { name: "User", icon: Server, position: "users" },
  { name: "Order", icon: Database, position: "orders" },
  { name: "Payment", icon: Activity, position: "payments" },
];

function Module({ icon: Icon, core = false, position = "", name }) {
  return (
    <div className={`automation-module ${core ? "automation-core" : position}`}>
      <div className="automation-cube">
        <div className="cube-face cube-top">
          <Icon strokeWidth={1.4} />
          <span>{name}</span>
        </div>
        <div className="cube-face cube-bottom" />
        <div className="cube-face cube-north">
          <i />
          <i />
          <i />
        </div>
        <div className="cube-face cube-south">
          <i />
          <i />
          <i />
        </div>
        <div className="cube-face cube-east">
          <b />
          <b />
          <b />
        </div>
        <div className="cube-face cube-west">
          <b />
          <b />
          <b />
        </div>
      </div>
    </div>
  );
}

export default function ReliabilityMark() {
  return (
    <figure className="reliability-mark">
      <div
        className="automation-stage"
        role="img"
        aria-label="Animated 3D cloud reliability system: User, Order, and Payment service modules send telemetry to an analysis core inside a rotating SLO protection ring. Decorative illustration, not live service status."
      >
        <div className="automation-world" aria-hidden="true">
          <div className="automation-platform" />
          <div className="automation-ring">
            <span />
            <span />
            <span />
          </div>
          <svg className="automation-circuits" viewBox="0 0 300 300">
            <g className="circuit-tracks">
              <path d="M58 62H150V150M242 65H202V150H150M150 244V150" />
            </g>
            <g className="circuit-packets">
              <path d="M58 62H150V150" />
              <path d="M242 65H202V150H150" />
              <path d="M150 244V150" />
            </g>
          </svg>
          {services.map(({ name, icon, position }) => (
            <Module key={name} name={name} icon={icon} position={position} />
          ))}
          <Module core name="SLO" icon={ShieldCheck} />
          <div className="automation-scan" />
        </div>
      </div>
    </figure>
  );
}
