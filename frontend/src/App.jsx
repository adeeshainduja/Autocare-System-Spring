import React from 'react';
import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';
import Navbar from './components/layout/Navbar';
import Footer from './components/layout/Footer';
import LandingPage from './pages/LandingPage';
import { useHealthCheck } from './hooks/useHealthCheck';

export default function App() {
  const healthState = useHealthCheck();

  return (
    <Router>
      <div className="min-h-screen flex flex-col bg-[#F6F7F9]">
        <Navbar healthState={healthState} />
        <main className="flex-1 flex flex-col">
          <Routes>
            <Route path="/" element={<LandingPage healthState={healthState} />} />
          </Routes>
        </main>
        <Footer />
      </div>
    </Router>
  );
}
