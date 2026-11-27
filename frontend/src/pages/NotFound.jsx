import React from 'react';
import { Link } from 'react-router-dom';
import { FileQuestion, Home } from 'lucide-react';

export default function NotFound() {
  return (
    <div className="min-h-screen flex items-center justify-center bg-[#F6F7F9] p-4">
      <div className="max-w-md w-full bg-white p-8 rounded-2xl shadow-md border border-gray-200 text-center">
        <div className="w-14 h-14 bg-gray-100 text-gray-500 rounded-full flex items-center justify-center mx-auto mb-4">
          <FileQuestion className="w-8 h-8" />
        </div>
        <h1 className="text-2xl font-bold text-[#0B1849] mb-2">Page Not Found (HTTP 404)</h1>
        <p className="text-sm text-[#4A4A4A] mb-6">
          The requested page does not exist or has been moved.
        </p>
        <Link
          to="/"
          className="inline-flex items-center gap-2 px-4 py-2.5 bg-[#0B1849] text-white text-sm font-semibold rounded-lg hover:bg-slate-800 transition-colors shadow-sm"
        >
          <Home className="w-4 h-4" />
          Go to Home
        </Link>
      </div>
    </div>
  );
}
