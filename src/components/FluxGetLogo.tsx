interface FluxGetLogoProps {
  size?: number;
  className?: string;
}

// Exact vector paths from android_repo/app/src/main/res/drawable/ic_fluxget_logo.xml
export function FluxGetLogo({ size = 28, className = '' }: FluxGetLogoProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 108 108"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={className}
      aria-label="FluxGet logo"
    >
      <g transform="translate(-22.8, -22.16) scale(6.4)">
        <path
          d="M6.2,8.3C6.2,6.81 7.41,5.6 8.9,5.6H16.4C16.4,7.35 15.05,8.4 13.2,8.4H9.1C7.6,8.4 6.65,9.15 6.2,10.5V8.3Z"
          style={{ fill: 'var(--fg-primary)' }}
        />
        <path
          d="M6.2,12.2C6.2,10.8 7.35,9.8 8.8,9.8H13.1C13.1,11.4 11.9,12.4 10.3,12.4H8.9V15.2C8.9,16.85 7.75,17.9 6.2,18.2V12.2Z"
          style={{ fill: 'var(--fg-primary)' }}
        />
        <path
          d="M13.4,11.6H16V15H17.8L14.7,18.2L11.6,15H13.4V11.6Z"
          fill="#6366F1"
        />
      </g>
    </svg>
  );
}
